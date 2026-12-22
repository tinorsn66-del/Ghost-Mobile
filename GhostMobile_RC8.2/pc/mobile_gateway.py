"""Local authenticated sensor ingress, no raw media, no remote control."""
import hmac,json,math,threading,time
from http.server import BaseHTTPRequestHandler,HTTPServer

class Gateway:
    def __init__(self,runtime,token,port=8788):
        if len(token)<32: raise ValueError('Token must have at least 32 characters')
        self.runtime=runtime; self.token=token; self.last={}; self.last_time={}; self.count=0
        gateway=self
        class Handler(BaseHTTPRequestHandler):
            def setup(self):
                super().setup();self.connection.settimeout(4)
            def do_POST(self):
                try:
                    if self.path!='/observe':return self.reply(404)
                    if not hmac.compare_digest(self.headers.get('Authorization','').encode(),('Bearer '+gateway.token).encode()):return self.reply(401)
                    if self.headers.get('Transfer-Encoding'):return self.reply(400)
                    size=int(self.headers.get('Content-Length','0'))
                    if not 0<size<=2048:return self.reply(400)
                    data=json.loads(self.rfile.read(size)); gateway.accept(data);self.reply(200)
                except (ValueError,TypeError,KeyError,OverflowError):self.reply(400)
                except Exception:self.reply(503)
            def reply(self,code):
                body=b'{"ok":true}' if code==200 else b'{"ok":false}'
                self.send_response(code);self.send_header('Content-Type','application/json');self.send_header('Content-Length',str(len(body)));self.send_header('Cache-Control','no-store');self.end_headers();self.wfile.write(body)
            def log_message(self,*args):pass
        self.server=HTTPServer(('127.0.0.1',port),Handler);self.thread=threading.Thread(target=self.server.serve_forever,daemon=True);self.thread.start()
    def accept(self,data):
        if not isinstance(data,dict):raise ValueError('object expected')
        kind=data['kind']; specs={'ping':set(),'vision':{'light','motion'},'hearing':{'rms','crossings'}}
        if kind not in specs or set(data)-{'kind'}-specs[kind]:raise ValueError('unknown field')
        if kind=='ping':return
        required={'light'} if kind=='vision' else {'rms','crossings'}
        if not required<=data.keys():raise ValueError('missing field')
        for k,v in data.items():
            if k!='kind' and (type(v) not in (int,float) or not math.isfinite(v) or not 0<=v<=1):raise ValueError('invalid feature')
        now=time.monotonic()
        if now-self.last_time.get(kind,-100)<.45:return
        self.last_time[kind]=now
        if kind=='vision':
            facts={'brightness': 'dark' if data['light']<.18 else 'bright' if data['light']>.65 else 'medium'}
            if 'motion' in data:facts['frame_change']='high' if data['motion']>.12 else 'low' if data['motion']>.025 else 'minimal'
        else:
            facts={'sound_level':'quiet' if data['rms']<.01 else 'loud' if data['rms']>.15 else 'moderate','zero_crossing_rate':'high' if data['crossings']>.25 else 'low' if data['crossings']<.05 else 'medium'}
        for k,v in facts.items():
            key=(kind,k)
            if self.last.get(key)==v:continue
            self.runtime.call('observe','mobile.'+kind,k,v,'L4.mobile.measured_features')
            self.last[key]=v;self.count+=1
    def close(self):
        self.server.shutdown();self.thread.join();self.server.server_close()
