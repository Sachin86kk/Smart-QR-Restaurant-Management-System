"""Offline, one-time migration. Source must be a consistent SQLite backup.
Requires psycopg[binary]. Target must have Flyway schema and be empty. Never run while old app writes.
"""
import os, sqlite3, sys
import psycopg
from psycopg import sql
tables=['tables','ingredients','menu','recipes','orders','order_items','stock_usage','stock_log','calls','users','sessions','guests','table_locks','meta']
identity={'tables','ingredients','menu','orders','order_items','stock_log','calls'}
if len(sys.argv)!=2: raise SystemExit('Usage: python scripts/import_sqlite.py /path/to/backup.db')
src=sqlite3.connect('file:'+os.path.abspath(sys.argv[1])+'?mode=ro',uri=True)
with psycopg.connect(os.environ['DATABASE_URL']) as dst, dst.cursor() as c:
 c.execute('SELECT pg_advisory_xact_lock(7346122031)')
 for t in tables:
  c.execute(sql.SQL('SELECT count(*) FROM {}').format(sql.Identifier(t)))
  if c.fetchone()[0]: raise RuntimeError('Target is not empty: '+t)
 for t in tables:
  cur=src.execute('SELECT * FROM '+t)
  cols=[d[0] for d in cur.description]
  rows=cur.fetchall()
  if rows: c.executemany(sql.SQL('INSERT INTO {} ({}) VALUES ({})').format(sql.Identifier(t),sql.SQL(',').join(map(sql.Identifier,cols)),sql.SQL(',').join(sql.Placeholder()*len(cols))),rows)
  c.execute(sql.SQL('SELECT count(*) FROM {}').format(sql.Identifier(t)))
  if c.fetchone()[0]!=len(rows): raise RuntimeError('Count mismatch '+t)
  if t in identity:
   c.execute(sql.SQL("SELECT setval(pg_get_serial_sequence(%s,'id'),COALESCE(max(id),1),count(*)>0) FROM {}").format(sql.Identifier(t)),(t,))
  print(t,len(rows))
 print('All row counts verified; transaction committed on successful exit.')
