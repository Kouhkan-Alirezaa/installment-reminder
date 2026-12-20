from pathlib import Path
import sqlite3,json,re
root=Path(__file__).resolve().parents[1];schemas=root/'app/schemas/com.local.installmentreminder.data.AppDatabase'
def create(conn,schema):
 for e in schema['entities']:
  conn.execute(e['createSql'].replace('${TABLE_NAME}',e['tableName']))
  for i in e['indices']:conn.execute(i['createSql'].replace('${TABLE_NAME}',e['tableName']))
old=json.loads((schemas/'1.json').read_text())['database'];new=json.loads((schemas/'2.json').read_text())['database']
c=sqlite3.connect(':memory:');c.execute('PRAGMA foreign_keys=ON');create(c,old)
l='00000000-0000-4000-8000-000000000001';i='00000000-0000-4000-8000-000000000002'
c.execute('INSERT INTO loans VALUES (?,?,?,?,?,?,?,?)',(l,'وام نمونه',2000000,1,20700,31,1000,1000))
c.execute('INSERT INTO installments VALUES (?,?,?,?,?,?,?,?)',(i,l,1,20700,31,1,1000,'MANUAL'))
c.execute('INSERT INTO policies VALUES (?,?,?,?)',('global',9,0,0));c.execute('INSERT INTO settings VALUES (?,?,?)',(1,1000,1))
c.execute('INSERT INTO scheduler VALUES (?,?,?,?,?)',(1,2,2,1000,None));c.execute('INSERT INTO delivery VALUES (?,?,?)',(20700,540,1000));c.commit()
names=[e['tableName'] for e in old['entities']];before={n:c.execute(f'SELECT * FROM {n} ORDER BY rowid').fetchall() for n in names}
source=(root/'app/src/main/java/com/local/installmentreminder/data/Database.kt').read_text()
sql=re.search(r'db.execSQL\("(ALTER TABLE settings[^"\n]+)"\)',source).group(1)
with c:c.execute(sql)
for n in names:
 rows=c.execute(f'SELECT * FROM {n} ORDER BY rowid').fetchall()
 if n=='settings':assert [r[:-1] for r in rows]==before[n] and rows[0][-1]=='SYSTEM'
 else:assert rows==before[n],n
expected=sqlite3.connect(':memory:');create(expected,new)
for n in names:
 assert c.execute(f'PRAGMA table_info({n})').fetchall()==expected.execute(f'PRAGMA table_info({n})').fetchall(),n
assert not c.execute('PRAGMA foreign_key_check').fetchall()
with c:c.execute("UPDATE settings SET themeMode='DARK' WHERE id=1")
assert c.execute('SELECT themeMode FROM settings WHERE id=1').fetchone()==('DARK',)
result='PASS: actual migration SQL preserves all six tables and existing values; default SYSTEM; schema matches Room v2 column definitions; foreign keys valid; DARK preference stored.\nHost SQLite check only; Android Room/device migration not executed.\n'
(root/'docs/THEME_MIGRATION_CHECK.txt').write_text(result);print(result)
