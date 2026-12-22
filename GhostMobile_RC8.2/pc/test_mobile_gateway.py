import json,unittest,urllib.request,urllib.error
from mobile_gateway import Gateway
class Fake:
    def __init__(self):self.calls=[]
    def call(self,*args):self.calls.append(args)
class Tests(unittest.TestCase):
    def setUp(self):self.r=Fake();self.g=Gateway(self.r,'a'*32,0);self.url='http://127.0.0.1:'+str(self.g.server.server_port)+'/observe'
    def tearDown(self):self.g.close()
    def send(self,data,token='a'*32):
        req=urllib.request.Request(self.url,json.dumps(data).encode(),{'Authorization':'Bearer '+token,'Content-Type':'application/json'})
        try:
            with urllib.request.urlopen(req,timeout=5) as r:return r.status
        except urllib.error.HTTPError as e:return e.code
    def test_auth(self):self.assertEqual(self.send({'kind':'ping'},'bad'),401)
    def test_ping(self):self.assertEqual(self.send({'kind':'ping'}),200);self.assertEqual(self.r.calls,[])
    def test_vision(self):self.assertEqual(self.send({'kind':'vision','light':.8,'motion':.1}),200);self.assertEqual(len(self.r.calls),2);self.assertEqual(self.r.calls[0][3],'bright')
    def test_hearing(self):self.assertEqual(self.send({'kind':'hearing','rms':.001,'crossings':.4}),200);self.assertEqual(self.r.calls[0][3],'quiet')
    def test_no_fake_motion(self):self.assertEqual(self.send({'kind':'vision','light':.1}),200);self.assertEqual(len(self.r.calls),1)
    def test_invalid(self):
        for x in [{'kind':'command'},{'kind':'vision','light':-1},{'kind':'hearing','rms':True,'crossings':.1},{'kind':'vision','light':float('nan')},{'kind':'vision','light':.1,'raw':'x'}]:self.assertEqual(self.send(x),400)
    def test_duplicate(self):
        self.send({'kind':'vision','light':.1});self.g.last_time.clear();self.send({'kind':'vision','light':.1});self.assertEqual(len(self.r.calls),1)
if __name__=='__main__':unittest.main()
