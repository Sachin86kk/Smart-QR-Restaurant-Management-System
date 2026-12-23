import os, sqlite3, secrets, time, json, io, hashlib, hmac
from pathlib import Path
from contextlib import contextmanager
from fastapi import FastAPI, Request, HTTPException
from fastapi.responses import FileResponse, StreamingResponse, JSONResponse
from fastapi.staticfiles import StaticFiles
import qrcode

ROOT=Path(__file__).parent
DB=Path(os.environ.get('DB_PATH',str(ROOT/'data'/'restaurant.db'))); DB.parent.mkdir(parents=True,exist_ok=True)
app=FastAPI(title='TableFlow')
app.mount('/static',StaticFiles(directory=ROOT/'static'),name='static')
@contextmanager
def db(write=False):
 c=sqlite3.connect(DB,timeout=15); c.row_factory=sqlite3.Row; c.execute('PRAGMA foreign_keys=ON'); c.execute('PRAGMA busy_timeout=15000')
 try:
  if write: c.execute('BEGIN IMMEDIATE')
  yield c; c.commit()
 except: c.rollback(); raise
 finally: c.close()
def rows(c,sql,args=()): return [dict(x) for x in c.execute(sql,args)]
def one(c,sql,args=()):
 r=c.execute(sql,args).fetchone(); return dict(r) if r else None
def fail(msg,code=400): raise HTTPException(code,msg)
TABLE_BOOKED = "This table is already booked by some other person. You can't order from this table. Please scan the available QR code to order."
def now(): return int(time.time())
def token(): return secrets.token_urlsafe(24)
def hashpw(p,s): return hashlib.pbkdf2_hmac('sha256',p.encode(),s.encode(),180000).hex()
def init():
 with db(True) as c:
  c.executescript('''CREATE TABLE IF NOT EXISTS tables(id INTEGER PRIMARY KEY, label TEXT NOT NULL UNIQUE, token TEXT UNIQUE NOT NULL, active INTEGER DEFAULT 1);
CREATE TABLE IF NOT EXISTS ingredients(id INTEGER PRIMARY KEY, name TEXT UNIQUE NOT NULL, unit TEXT NOT NULL, stock REAL NOT NULL CHECK(stock>=0), threshold REAL NOT NULL CHECK(threshold>=0));
CREATE TABLE IF NOT EXISTS menu(id INTEGER PRIMARY KEY, name TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, price INTEGER NOT NULL CHECK(price>=0), veg INTEGER NOT NULL, emoji TEXT NOT NULL, active INTEGER DEFAULT 1);
CREATE TABLE IF NOT EXISTS recipes(menu_id INTEGER REFERENCES menu(id), ingredient_id INTEGER REFERENCES ingredients(id), qty REAL CHECK(qty>0), PRIMARY KEY(menu_id,ingredient_id));
CREATE TABLE IF NOT EXISTS orders(id INTEGER PRIMARY KEY AUTOINCREMENT, table_id INTEGER REFERENCES tables(id), table_label TEXT NOT NULL, guest TEXT NOT NULL, request_id TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'Received', total INTEGER NOT NULL, note TEXT NOT NULL, created INTEGER NOT NULL, updated INTEGER NOT NULL, UNIQUE(guest,request_id));
CREATE TABLE IF NOT EXISTS order_items(id INTEGER PRIMARY KEY, order_id INTEGER REFERENCES orders(id), menu_id INTEGER REFERENCES menu(id), name TEXT NOT NULL, qty INTEGER NOT NULL, price INTEGER NOT NULL, note TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS stock_usage(order_id INTEGER REFERENCES orders(id), ingredient_id INTEGER REFERENCES ingredients(id), qty REAL NOT NULL, PRIMARY KEY(order_id,ingredient_id));
CREATE TABLE IF NOT EXISTS stock_log(id INTEGER PRIMARY KEY, ingredient_id INTEGER REFERENCES ingredients(id), delta REAL NOT NULL, reason TEXT NOT NULL, created INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS calls(id INTEGER PRIMARY KEY, table_id INTEGER REFERENCES tables(id), table_label TEXT NOT NULL, guest TEXT NOT NULL, kind TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'Open', created INTEGER NOT NULL, updated INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS users(role TEXT PRIMARY KEY, salt TEXT NOT NULL, password TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS sessions(token TEXT PRIMARY KEY, role TEXT NOT NULL REFERENCES users(role), expires INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS guests(token TEXT PRIMARY KEY, table_id INTEGER REFERENCES tables(id), qr_token TEXT NOT NULL, expires INTEGER NOT NULL);
CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY,value TEXT NOT NULL);
CREATE TABLE IF NOT EXISTS table_locks(table_id INTEGER PRIMARY KEY REFERENCES tables(id),guest_token TEXT NOT NULL,locked_at INTEGER NOT NULL);''')
  c.execute('BEGIN IMMEDIATE')
  if not one(c,"SELECT * FROM meta WHERE key='table_lock_v1'"):
   c.execute("""INSERT OR IGNORE INTO table_locks(table_id,guest_token,locked_at)
    SELECT o.table_id,o.guest,o.created FROM orders o
    WHERE o.status IN ('Received','Preparing','Ready')
    AND o.id=(SELECT MIN(x.id) FROM orders x WHERE x.table_id=o.table_id AND x.status IN ('Received','Preparing','Ready'))""")
   c.execute("INSERT INTO meta VALUES('table_lock_v1','1')")
  if one(c,"SELECT * FROM meta WHERE key='seeded'"): return
  for role in ('admin','kitchen','waiter'):
   p=os.environ.get(role.upper()+'_PASSWORD') or secrets.token_urlsafe(12)
   s=secrets.token_hex(16); c.execute('INSERT INTO users VALUES(?,?,?)',(role,s,hashpw(p,s)))
   if not os.environ.get(role.upper()+'_PASSWORD'): print(f'Initial {role} password: {p}',flush=True)
  for i in range(1,7): c.execute('INSERT INTO tables(label,token) VALUES(?,?)',(f'Table {i:02}',token()))
  for v in [('Paneer','kg',12,2),('Rice','kg',20,4),('Chicken','kg',15,3),('Flour','kg',15,3),('Vegetables','kg',18,3),('Milk','L',10,2),('Coffee','kg',3,0.5),('Soft drink','bottle',48,10),('Cooking oil','L',8,2)]: c.execute('INSERT INTO ingredients(name,unit,stock,threshold) VALUES(?,?,?,?)',v)
  data=[('Paneer Tikka','Starters','Smoky tandoori paneer, mint chutney',249,1,'🧀',[(1,.2),(5,.08),(9,.025)]),('Crispy Veg Spring Rolls','Starters','Golden rolls with sweet chilli dip',179,1,'🥟',[(4,.12),(5,.15),(9,.04)]),('Butter Chicken','Mains','Creamy tomato gravy, tender chicken',349,0,'🍗',[(3,.25),(6,.08),(9,.03)]),('Paneer Butter Masala','Mains','Rich and creamy tomato gravy',289,1,'🍛',[(1,.2),(6,.08),(9,.03)]),('Chicken Biryani','Mains','Fragrant basmati and aromatic spices',299,0,'🍚',[(2,.22),(3,.2),(9,.03)]),('Veg Fried Rice','Mains','Wok-tossed rice and fresh vegetables',199,1,'🥗',[(2,.2),(5,.15),(9,.03)]),('Butter Naan','Breads','Soft tandoor-baked bread',59,1,'🫓',[(4,.1),(6,.02)]),('Cold Coffee','Drinks','Chilled creamy coffee',139,1,'☕',[(6,.25),(7,.02)]),('Soft Drink','Drinks','Chilled bottled beverage',59,1,'🥤',[(8,1)])]
  for *m,recipe in data:
   mid=c.execute('INSERT INTO menu(name,category,description,price,veg,emoji) VALUES(?,?,?,?,?,?)',(*m[:3],m[3]*100,*m[4:])).lastrowid
   c.executemany('INSERT INTO recipes VALUES(?,?,?)',[(mid,i,q) for i,q in recipe])
  c.execute("INSERT INTO meta VALUES('seeded','1')")
init()
def staff(c,r,*roles):
 t=r.headers.get('authorization','').removeprefix('Bearer '); s=one(c,'SELECT role FROM sessions WHERE token=? AND expires>?',(t,now()))
 if not s: fail('Please sign in',401)
 if s['role'] not in roles: fail('Permission denied',403)
 return s['role']
def table_owner(c,table_id):
 return one(c,'SELECT guest_token,locked_at FROM table_locks WHERE table_id=?',(table_id,))
def check_table_lock(c,table_id,guest_token):
 lock=table_owner(c,table_id)
 if lock and not hmac.compare_digest(lock['guest_token'],guest_token or ''): fail(TABLE_BOOKED,423)
 return lock
def guest(c,r):
 t=r.headers.get('x-guest','')
 g=one(c,'SELECT g.*,t.label,t.active,t.token current_token FROM guests g JOIN tables t ON g.table_id=t.id WHERE g.token=?',(t,))
 if not g or not g['active'] or g['qr_token']!=g['current_token']: fail('Dining session ended or expired. Please scan the table QR again.',401)
 lock=check_table_lock(c,g['table_id'],t)
 if not lock and g['expires']<=now(): fail('Dining session expired. Please scan the table QR again.',401)
 return g
def menu_list(c,all_items=False):
 result=rows(c,'SELECT * FROM menu'+('' if all_items else ' WHERE active=1')+' ORDER BY id')
 for m in result:
  m['recipe']=rows(c,'SELECT r.ingredient_id,r.qty,i.name,i.unit,i.stock FROM recipes r JOIN ingredients i ON i.id=r.ingredient_id WHERE menu_id=?',(m['id'],))
  m['available']=min((int((x['stock']+1e-8)/x['qty']) for x in m['recipe']),default=0)
  if not all_items: del m['recipe']
 return result
def order_list(c,where='',args=()):
 result=rows(c,'SELECT id,table_id,table_label,status,total,note,created,updated FROM orders '+where+' ORDER BY id',args)
 for o in result: o['items']=rows(c,'SELECT oi.name,oi.qty,oi.price,oi.note,COALESCE(m.emoji,\'🍽️\') AS emoji FROM order_items oi LEFT JOIN menu m ON m.id=oi.menu_id WHERE oi.order_id=? ORDER BY oi.id',(o['id'],))
 return result
def required_str(d,k,n=120):
 s=d.get(k,'');
 if not isinstance(s,str) or not s.strip() or len(s)>n: fail('Invalid '+k)
 return s.strip()
def number(d,k,minimum=0,maximum=1000000):
 import math
 try: v=float(d[k])
 except: fail('Invalid '+k)
 if not math.isfinite(v) or not minimum<=v<=maximum: fail('Invalid '+k)
 return v
@app.exception_handler(sqlite3.IntegrityError)
async def conflict(r,e): return JSONResponse({'detail':'Duplicate or invalid record'},409)
@app.get('/')
@app.get('/t/{qr}')
@app.get('/admin')
@app.get('/kitchen')
@app.get('/waiter')
def index(qr:str=''): return FileResponse(ROOT/'static'/'index.html')
@app.get('/health')
def health(): return {'ok':True}
@app.post('/api/login')
async def login(r:Request):
 d=await r.json(); role=d.get('role'); p=d.get('password','')
 with db(True) as c:
  u=one(c,'SELECT * FROM users WHERE role=?',(role,))
  if not u or not isinstance(p,str) or len(p)>256 or not hmac.compare_digest(u['password'],hashpw(p,u['salt'])): fail('Invalid credentials',401)
  t=token(); c.execute('INSERT INTO sessions VALUES(?,?,?)',(t,role,now()+43200)); return {'token':t,'role':role}
@app.post('/api/logout')
def logout(r:Request):
 with db(True) as c: c.execute('DELETE FROM sessions WHERE token=?',(r.headers.get('authorization','').removeprefix('Bearer '),))
 return {'ok':True}
@app.post('/api/guest/{qr}')
def join(qr:str,r:Request):
 with db(True) as c:
  t=one(c,'SELECT * FROM tables WHERE token=? AND active=1',(qr,))
  if not t: fail('This table QR is inactive or invalid',404)
  old=r.headers.get('x-guest',''); lock=check_table_lock(c,t['id'],old)
  g=one(c,'SELECT * FROM guests WHERE token=? AND qr_token=? AND table_id=?',(old,qr,t['id']))
  if g and (lock or g['expires']>now()):
   c.execute('UPDATE guests SET expires=? WHERE token=?',(now()+43200,old))
   return {'guest':old,'table':t['label']}
  if lock: fail(TABLE_BOOKED,423)
  k=token(); c.execute('INSERT INTO guests VALUES(?,?,?,?)',(k,t['id'],qr,now()+43200)); return {'guest':k,'table':t['label']}
@app.get('/api/customer')
def customer(r:Request):
 with db() as c:
  g=guest(c,r); return {'table':g['label'],'menu':menu_list(c),'orders':order_list(c,'WHERE guest=?',(g['token'],)),'calls':rows(c,'SELECT id,kind,status,created FROM calls WHERE guest=? ORDER BY id DESC',(g['token'],))}
@app.post('/api/orders')
async def place(r:Request):
 d=await r.json(); rid=required_str(d,'request_id',100); items=d.get('items',[])
 if not isinstance(items,list) or not 1<=len(items)<=50: fail('Cart is empty or too large')
 with db(True) as c:
  g=guest(c,r); existing=one(c,'SELECT id FROM orders WHERE guest=? AND request_id=?',(g['token'],rid))
  if existing: return existing
  selected=[]; usage={}; total=0
  for x in items:
   mid=x.get('id'); qty=x.get('qty'); note=str(x.get('note',''))[:200]
   if type(mid)!=int or type(qty)!=int or not 1<=qty<=50: fail('Invalid quantity')
   m=one(c,'SELECT * FROM menu WHERE id=? AND active=1',(mid,)); recipe=rows(c,'SELECT * FROM recipes WHERE menu_id=?',(mid,))
   if not m or not recipe: fail('Item unavailable',409)
   for z in recipe: usage[z['ingredient_id']]=usage.get(z['ingredient_id'],0)+z['qty']*qty
   selected.append((mid,m['name'],qty,m['price'],note)); total+=m['price']*qty
  for iid,q in usage.items():
   i=one(c,'SELECT * FROM ingredients WHERE id=?',(iid,))
   if i['stock']+1e-8<q: fail(i['name']+' is out of stock for this quantity',409)
  # Claim and order creation share a single SQLite write transaction.
  c.execute('INSERT OR IGNORE INTO table_locks(table_id,guest_token,locked_at) VALUES(?,?,?)',(g['table_id'],g['token'],now()))
  check_table_lock(c,g['table_id'],g['token'])
  oid=c.execute('INSERT INTO orders(table_id,table_label,guest,request_id,status,total,note,created,updated) VALUES(?,?,?,?,?,?,?,?,?)',(g['table_id'],g['label'],g['token'],rid,'Received',total,str(d.get('note',''))[:300],now(),now())).lastrowid
  c.executemany('INSERT INTO order_items(order_id,menu_id,name,qty,price,note) VALUES(?,?,?,?,?,?)',[(oid,*x) for x in selected])
  for iid,q in usage.items():
   c.execute('UPDATE ingredients SET stock=max(0,stock-?) WHERE id=?',(q,iid)); c.execute('INSERT INTO stock_usage VALUES(?,?,?)',(oid,iid,q)); c.execute('INSERT INTO stock_log(ingredient_id,delta,reason,created) VALUES(?,?,?,?)',(iid,-q,f'Order #{oid}',now()))
  return {'id':oid}
@app.post('/api/calls')
async def call(r:Request):
 d=await r.json(); kind=d.get('kind','Waiter')
 if kind not in ['Waiter','Water','Bill']: fail('Invalid request')
 with db(True) as c:
  g=guest(c,r); x=one(c,"SELECT id FROM calls WHERE table_id=? AND kind=? AND status!='Done'",(g['table_id'],kind))
  if x: return x
  if one(c,'SELECT id FROM calls WHERE table_id=? AND kind=? AND created>?',(g['table_id'],kind,now()-30)): fail('Please wait before requesting again',429)
  i=c.execute('INSERT INTO calls(table_id,table_label,guest,kind,created,updated) VALUES(?,?,?,?,?,?)',(g['table_id'],g['label'],g['token'],kind,now(),now())).lastrowid; return {'id':i}
@app.get('/api/staff')
def staff_data(r:Request):
 with db() as c:
  role=staff(c,r,'admin','kitchen','waiter'); result={'role':role,'orders':order_list(c),'calls':rows(c,'SELECT id,table_id,table_label,kind,status,created,updated FROM calls ORDER BY id')}
  if role=='admin': result.update(tables=rows(c,'SELECT t.*, CASE WHEN l.table_id IS NULL THEN 0 ELSE 1 END AS booked,l.locked_at FROM tables t LEFT JOIN table_locks l ON l.table_id=t.id ORDER BY t.id'),ingredients=rows(c,'SELECT * FROM ingredients ORDER BY id'),menu=menu_list(c,True),stock_log=rows(c,'SELECT l.*,i.name,i.unit FROM stock_log l JOIN ingredients i ON i.id=l.ingredient_id ORDER BY l.id DESC LIMIT 100'))
  return result
@app.post('/api/orders/{oid}/status')
async def status(oid:int,r:Request):
 d=await r.json(); target=d.get('status'); transitions={'Received':'Preparing','Preparing':'Ready','Ready':'Served'}
 with db(True) as c:
  role=staff(c,r,'admin','kitchen','waiter'); o=one(c,'SELECT * FROM orders WHERE id=?',(oid,))
  if not o: fail('Order not found',404)
  if target=='Cancelled' and o['status']=='Received' and role=='admin':
   for u in rows(c,'SELECT * FROM stock_usage WHERE order_id=?',(oid,)):
    c.execute('UPDATE ingredients SET stock=stock+? WHERE id=?',(u['qty'],u['ingredient_id'])); c.execute('INSERT INTO stock_log(ingredient_id,delta,reason,created) VALUES(?,?,?,?)',(u['ingredient_id'],u['qty'],f'Cancelled #{oid}',now()))
  elif transitions.get(o['status'])!=target or (role=='kitchen' and target=='Served') or (role=='waiter' and target!='Served'): fail('Invalid status transition',409)
  c.execute('UPDATE orders SET status=?,updated=? WHERE id=?',(target,now(),oid)); return {'ok':True}
@app.post('/api/calls/{cid}/status')
async def call_status(cid:int,r:Request):
 d=await r.json(); target=d.get('status')
 with db(True) as c:
  staff(c,r,'admin','waiter'); x=one(c,'SELECT * FROM calls WHERE id=?',(cid,))
  if not x or {'Open':'Acknowledged','Acknowledged':'Done'}.get(x['status'])!=target: fail('Invalid request status',409)
  c.execute('UPDATE calls SET status=?,updated=? WHERE id=?',(target,now(),cid)); return {'ok':True}
@app.post('/api/tables')
async def table_add(r:Request):
 d=await r.json(); label=required_str(d,'label',50)
 with db(True) as c: staff(c,r,'admin'); c.execute('INSERT INTO tables(label,token) VALUES(?,?)',(label,token()))
 return {'ok':True}
@app.post('/api/tables/{tid}')
async def table_update(tid:int,r:Request):
 d=await r.json()
 with db(True) as c:
  staff(c,r,'admin'); t=one(c,'SELECT * FROM tables WHERE id=?',(tid,))
  if not t: fail('Table not found',404)
  if d.get('rotate') or 'active' in d:
   if table_owner(c,tid): fail('Release the dining session before changing this table or QR',409)
   if one(c,"SELECT id FROM orders WHERE table_id=? AND status IN ('Received','Preparing','Ready')",(tid,)): fail('Finish active orders before changing the QR',409)
  if d.get('rotate'): c.execute('UPDATE tables SET token=? WHERE id=?',(token(),tid))
  if 'active' in d: c.execute('UPDATE tables SET active=? WHERE id=?',(int(bool(d['active'])),tid))
 return {'ok':True}
@app.post('/api/tables/{tid}/release')
def release_table(tid:int,r:Request):
 with db(True) as c:
  staff(c,r,'admin')
  if not one(c,'SELECT id FROM tables WHERE id=?',(tid,)): fail('Table not found',404)
  if not table_owner(c,tid): fail('Table is already available',409)
  if one(c,"SELECT id FROM orders WHERE table_id=? AND status IN ('Received','Preparing','Ready')",(tid,)): fail('Finish or cancel all active orders before releasing this table',409)
  if one(c,"SELECT id FROM calls WHERE table_id=? AND status!='Done'",(tid,)): fail('Complete all pending waiter requests before releasing this table',409)
  c.execute('DELETE FROM guests WHERE table_id=?',(tid,))
  c.execute('DELETE FROM table_locks WHERE table_id=?',(tid,))
 return {'ok':True}
@app.get('/api/qr/{tid}')
def qr_image(tid:int,r:Request):
 with db() as c:
  staff(c,r,'admin'); t=one(c,'SELECT * FROM tables WHERE id=?',(tid,))
  if not t: fail('Table not found',404)
  base=os.environ.get('PUBLIC_BASE_URL','').rstrip('/') or str(r.base_url).rstrip('/')
  img=qrcode.make(base+'/t/'+t['token']); b=io.BytesIO(); img.save(b,format='PNG'); b.seek(0)
  return StreamingResponse(b,media_type='image/png')
@app.post('/api/ingredients')
async def ingredient_add(r:Request):
 d=await r.json(); name=required_str(d,'name'); unit=required_str(d,'unit',20); stock=number(d,'stock'); threshold=number(d,'threshold')
 with db(True) as c:
  staff(c,r,'admin'); iid=c.execute('INSERT INTO ingredients(name,unit,stock,threshold) VALUES(?,?,?,?)',(name,unit,stock,threshold)).lastrowid; c.execute('INSERT INTO stock_log(ingredient_id,delta,reason,created) VALUES(?,?,?,?)',(iid,stock,'Opening stock',now()))
 return {'ok':True}
@app.post('/api/ingredients/{iid}')
async def ingredient_edit(iid:int,r:Request):
 d=await r.json(); delta=number(d,'delta',-1000000,1000000); reason=required_str(d,'reason')
 with db(True) as c:
  staff(c,r,'admin'); i=one(c,'SELECT * FROM ingredients WHERE id=?',(iid,))
  if not i or i['stock']+delta<0: fail('Stock cannot be negative')
  c.execute('UPDATE ingredients SET stock=stock+? WHERE id=?',(delta,iid)); c.execute('INSERT INTO stock_log(ingredient_id,delta,reason,created) VALUES(?,?,?,?)',(iid,delta,reason,now()))
  if 'threshold' in d: c.execute('UPDATE ingredients SET threshold=? WHERE id=?',(number(d,'threshold'),iid))
 return {'ok':True}
@app.post('/api/menu')
@app.post('/api/menu/{mid}')
async def menu_edit(r:Request,mid:int=0):
 d=await r.json()
 with db(True) as c:
  staff(c,r,'admin')
  if mid and set(d)=={'active'}:
   c.execute('UPDATE menu SET active=? WHERE id=?',(int(bool(d['active'])),mid)); return {'ok':True}
  name=required_str(d,'name'); cat=required_str(d,'category',60); desc=required_str(d,'description',300); price=round(number(d,'price',1,100000)*100); veg=int(bool(d.get('veg'))); emoji=str(d.get('emoji','🍽️'))[:12]; recipe=d.get('recipe',[])
  if not isinstance(recipe,list) or not recipe: fail('Add at least one ingredient')
  ing={}
  for x in recipe:
   iid=x.get('ingredient_id'); q=number(x,'qty',0.00001,10000)
   if type(iid)!=int or not one(c,'SELECT id FROM ingredients WHERE id=?',(iid,)) or iid in ing: fail('Invalid or duplicate ingredient')
   ing[iid]=q
  if mid:
   if not one(c,'SELECT id FROM menu WHERE id=?',(mid,)): fail('Menu item not found',404)
   c.execute('UPDATE menu SET name=?,category=?,description=?,price=?,veg=?,emoji=? WHERE id=?',(name,cat,desc,price,veg,emoji,mid)); c.execute('DELETE FROM recipes WHERE menu_id=?',(mid,))
  else: mid=c.execute('INSERT INTO menu(name,category,description,price,veg,emoji) VALUES(?,?,?,?,?,?)',(name,cat,desc,price,veg,emoji)).lastrowid
  c.executemany('INSERT INTO recipes VALUES(?,?,?)',[(mid,i,q) for i,q in ing.items()]);
  if 'active' in d: c.execute('UPDATE menu SET active=? WHERE id=?',(int(bool(d['active'])),mid))
  return {'ok':True}
