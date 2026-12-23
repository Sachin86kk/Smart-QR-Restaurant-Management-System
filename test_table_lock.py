import asyncio, os, tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from types import SimpleNamespace
from fastapi import HTTPException
with tempfile.TemporaryDirectory() as td:
 os.environ['DB_PATH']=str(Path(td)/'test.sqlite')
 os.environ['ADMIN_PASSWORD']='test-admin'
 os.environ['KITCHEN_PASSWORD']='test-kitchen'
 os.environ['WAITER_PASSWORD']='test-waiter'
 import app as a
 class Req:
  def __init__(self,token='',body=None,staff=False):
   self.headers={'authorization':'Bearer '+token} if staff else {'x-guest':token}
   self.body=body or {}
  async def json(self): return self.body
 def act(fn,*args): return asyncio.run(fn(*args))
 def expect(code,fn,*args):
  try: fn(*args)
  except HTTPException as e: assert e.status_code==code,(e.status_code,e.detail); return
  raise AssertionError(f'Expected {code}')
 with a.db() as c: tables=a.rows(c,'SELECT * FROM tables ORDER BY id')
 qr=tables[0]['token']; tid=tables[0]['id']; g1=a.join(qr,Req())['guest']; g2=a.join(qr,Req())['guest']
 admin=act(a.login,Req(body={'role':'admin','password':'test-admin'}))['token']
 kitchen=act(a.login,Req(body={'role':'kitchen','password':'test-kitchen'}))['token']
 waiter=act(a.login,Req(body={'role':'waiter','password':'test-waiter'}))['token']
 def order(g,rid,qty=1): return act(a.place,Req(g,{'request_id':rid,'items':[{'id':1,'qty':qty}]}))
 expect(400,order,g1,'invalid',0)
 with a.db() as c: assert not a.table_owner(c,tid)
 def race(g):
  try: return g,order(g,'race')['id']
  except HTTPException as e: return g,e.status_code
 with ThreadPoolExecutor(max_workers=2) as ex: results=list(ex.map(race,[g1,g2]))
 assert sorted(v for _,v in results)==[1,423],results
 owner=next(g for g,v in results if v==1); other=next(g for g,v in results if v==423)
 assert a.join(qr,Req(owner))['guest']==owner
 expect(423,a.join,qr,Req())
 expect(423,a.join,qr,Req(other))
 expect(423,a.customer,Req(other))
 expect(423,order,other,'blocked')
 expect(423,act,a.call,Req(other,{'kind':'Waiter'}))
 assert order(owner,'race')['id']==1
 second=order(owner,'more')['id']
 assert second==2
 assert len(a.customer(Req(owner))['orders'])==2
 assert a.staff_data(Req(admin,staff=True))['tables'][0]['booked']==1
 assert 'guest_token' not in a.staff_data(Req(admin,staff=True))['tables'][0]
 expect(403,a.release_table,tid,Req(waiter,staff=True))
 expect(409,a.release_table,tid,Req(admin,staff=True))
 for oid in (1,2):
  for s,t in [('Preparing',kitchen),('Ready',kitchen),('Served',waiter)]:
   act(a.status,oid,Req(t,{'status':s},True))
 expect(423,a.join,qr,Req())
 cid=act(a.call,Req(owner,{'kind':'Water'}))['id']
 expect(409,a.release_table,tid,Req(admin,staff=True))
 for s in ['Acknowledged','Done']: act(a.call_status,cid,Req(waiter,{'status':s},True))
 a.release_table(tid,Req(admin,staff=True))
 expect(401,a.customer,Req(owner))
 expect(401,order,other,'old')
 assert a.staff_data(Req(admin,staff=True))['tables'][0]['booked']==0
 fresh=a.join(qr,Req())['guest']; assert fresh not in (g1,g2)
 assert order(fresh,'new')['id']==3
 assert len(a.customer(Req(fresh))['orders'])==1
 g3=a.join(tables[1]['token'],Req())['guest']; assert order(g3,'independent')['id']==4
 a.init()
 expect(423,a.join,qr,Req())
 # Simulate upgrade with active legacy orders and an absent migration marker.
 with a.db(True) as c:
  c.execute("DELETE FROM meta WHERE key='table_lock_v1'")
  c.execute('DELETE FROM table_locks')
 a.init()
 assert a.join(qr,Req(fresh))['guest']==fresh
 expect(423,a.join,qr,Req())
 print('PASS: exclusive table locks, concurrent orders, owner retries, all guest endpoints, release, revocation, independent tables, migration',flush=True)
