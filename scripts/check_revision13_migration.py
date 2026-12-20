from pathlib import Path
import sqlite3,json,re
root=Path(__file__).resolve().parents[1];schemas=root/'app/schemas/com.local.installmentreminder.data.AppDatabase'
source=(root/'app/src/main/java/com/local/installmentreminder/data/Database.kt').read_text()
alters=re.findall(r'db.execSQL\("(ALTER TABLE [^"\n]+)"\)',source)
def create(c,version):
 schema=json.loads((schemas/f'{version}.json').read_text())['database']
 for e in schema['entities']:
  c.execute(e['createSql'].replace('${TABLE_NAME}',e['tableName']))
  for i in e['indices']:c.execute(i['createSql'].replace('${TABLE_NAME}',e['tableName']))
 return [e['tableName'] for e in schema['entities']]
for version in (1,2):
 c=sqlite3.connect(':memory:');c.execute('PRAGMA foreign_keys=ON');tables=create(c,version)
 l='00000000-0000-4000-8000-000000000001';i='00000000-0000-4000-8000-000000000002'
 c.execute('INSERT INTO loans VALUES (?,?,?,?,?,?,?,?)',(l,'وام نمونه',2000000,1,20700,31,1000,1000))
 c.execute('INSERT INTO installments VALUES (?,?,?,?,?,?,?,?)',(i,l,1,20700,31,1,1000,'MANUAL'))
 c.execute('INSERT INTO policies VALUES (?,?,?,?)',('global',9,0,0))
 c.execute('INSERT INTO settings VALUES (?,?,?)' if version==1 else 'INSERT INTO settings VALUES (?,?,?,?)',(1,1000,1) if version==1 else (1,1000,1,'DARK'))
 c.execute('INSERT INTO scheduler VALUES (?,?,?,?,?)',(1,2,2,1000,None));c.execute('INSERT INTO delivery VALUES (?,?,?)',(20700,540,1000));c.commit()
 before={n:c.execute(f'SELECT * FROM {n} ORDER BY rowid').fetchall() for n in tables}
 with c:
  for sql in alters[(0 if version==1 else 1):]:c.execute(sql)
 for n in tables:
  after=c.execute(f'SELECT * FROM {n} ORDER BY rowid').fetchall()
  for old,new in zip(before[n],after):assert tuple(new[:len(old)])==old,(version,n)
  assert len(after)==len(before[n])
 assert c.execute('SELECT intervalHours FROM policies').fetchone()==(24,)
 assert c.execute('SELECT amountOverride FROM installments').fetchone()==(None,)
 assert not c.execute('PRAGMA foreign_key_check').fetchall()
 expected=sqlite3.connect(':memory:');create(expected,3)
 for n in tables:assert c.execute(f'PRAGMA table_info({n})').fetchall()==expected.execute(f'PRAGMA table_info({n})').fetchall(),(version,n)
 c.close();expected.close()
result='PASS: actual migrations 1→2→3 and 2→3 preserve all existing columns and records; defaults daily/NULL amount override; exact Room v3 column definitions and foreign keys verified.\nHost SQLite verification, not Android device execution.\n'
(root/'docs/REVISION13_MIGRATION_CHECK.txt').write_text(result);print(result)
