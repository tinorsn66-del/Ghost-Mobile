"""Offline RC7 entry point. Test duration belongs to the runner, not L1."""
import os
from mobile_gateway import Gateway
import argparse,collections,json,time,signal,threading,sqlite3
from contextlib import closing
from pathlib import Path
from red_runtime import Runtime

def main():
    p=argparse.ArgumentParser(); p.add_argument('--minutes',type=float,default=0);p.add_argument('--output',type=Path,default=Path('runs/rc7'));p.add_argument('--offline',action='store_true');p.add_argument('--free',action='store_true');p.add_argument('--fixture',action='store_true',help='Explicit synthetic test observations; never use production memory');p.add_argument('--mobile-port',type=int,default=8788);a=p.parse_args()
    token=os.environ.get('GHOST_MOBILE_TOKEN','')
    if len(token)<32:p.error('Set GHOST_MOBILE_TOKEN to a random secret of at least 32 characters')
    if a.fixture:p.error('Mobile runner does not accept synthetic fixtures')
    if a.minutes<0:p.error('minutes must be nonnegative')
    a.output.mkdir(parents=True,exist_ok=True); dbpath=a.output/'ghost_test.db'
    if a.fixture and dbpath.exists():p.error('Fixture requires a fresh database')
    session=a.output/'sessions'/str(time.time_ns());session.mkdir(parents=True); started=time.monotonic(); stop=threading.Event(); counts=collections.Counter(); actions=collections.Counter(); status='running'; rt={}; cursor=0; last_cognition=None; first_cognition=None; late_cognition=0; session_wall=time.time()
    if dbpath.exists():
        with closing(sqlite3.connect(dbpath.resolve().as_uri()+'?mode=ro',uri=True)) as reader:
            cursor=reader.execute('SELECT coalesce(max(id),0) FROM l2_bus').fetchone()[0]
    for sig in (signal.SIGINT,signal.SIGTERM):signal.signal(sig,lambda *_:stop.set())
    def report():
        data={'status':status,'elapsed_seconds':time.monotonic()-started,'events':dict(counts),'actions':dict(actions),'runtime':rt,'fixture':a.fixture,'cognition_timing':{'first_event_offset_seconds':first_cognition,'last_event_offset_seconds':last_cognition,'events_after_first_5_seconds':late_cognition},'scope':'session events only; no subjective awareness claims'}
        for path in (session/'report.json',a.output/'report.json'):
            tmp=path.with_suffix('.tmp');tmp.write_text(json.dumps(data,ensure_ascii=False,indent=2));tmp.replace(path)
    try:
        with Runtime(dbpath) as r,(session/'events.jsonl').open('a') as log:
            gateway=Gateway(r,token,a.mobile_port)
            try:
                if a.fixture:
                    for s,t,o in [('a','is_a','b'),('b','is_a','c'),('c','is_a','d'),('d','related','e')]:r.call('observe',s,t,o,'fixture.synthetic')
                    for i in range(32):r.call('observe',f'fixture_{i}',('alpha','beta','alpha','gamma')[i%4],f'value_{i}','fixture.synthetic')
                while not stop.is_set() and (not a.minutes or time.monotonic()-started<a.minutes*60):
                    for row in r.call('poll',cursor,1000):
                        cursor=row['id'];counts[row['topic']]+=1;log.write(json.dumps(row,ensure_ascii=False)+'\n')
                        if row['topic']=='cognition':
                            actions[row['payload']['action']]+=1
                            offset=max(0.,row['stamp']-session_wall); first_cognition=offset if first_cognition is None else first_cognition; last_cognition=offset; late_cognition+=int(offset>=5.)
                    log.flush(); rt=r.call('status'); report();stop.wait(.5)
                rt=r.call('status')
            finally:gateway.close()
        # Drain events committed during owner shutdown.
        with closing(sqlite3.connect(dbpath)) as reader,(session/'events.jsonl').open('a') as log:
            for i,t,raw,stamp in reader.execute('SELECT id,topic,payload,stamp FROM l2_bus WHERE id>? ORDER BY id',(cursor,)):
                payload=json.loads(raw); counts[t]+=1;log.write(json.dumps(dict(id=i,topic=t,payload=payload,stamp=stamp),ensure_ascii=False)+'\n')
                if t=='cognition':
                    actions[payload['action']]+=1
                    offset=max(0.,stamp-session_wall);first_cognition=offset if first_cognition is None else first_cognition;last_cognition=offset;late_cognition+=int(offset>=5.)
        status='interrupted' if stop.is_set() else 'completed'
    except BaseException:
        status='failed';raise
    finally:report();print(json.dumps({'status':status,'report':str(session/'report.json')}),flush=True)
if __name__=='__main__':main()
