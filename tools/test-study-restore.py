"""Golden compatibility check using generated data only; no device or user snapshot."""
import gzip
import json
from pathlib import Path
import runpy
import shutil
import sqlite3
import tempfile

ROOT = Path(__file__).resolve().parents[1]
convert = runpy.run_path(str(ROOT/'tools/make-study-restore.py'))['convert']
gold = ROOT/'app/src/androidTest/assets/restore-golden.bin'
with tempfile.TemporaryDirectory() as tmp:
    p = Path(tmp)
    source = p/'fixture'
    (source/'databases').mkdir(parents=True)
    for name in ['cache', 'code_cache']:
        (source/name).mkdir()
    schema = json.loads((ROOT/'app/schemas/org.openlearntube.StudyDb/2.json').read_text())['database']
    db = sqlite3.connect(source/'databases/study.db')
    for ent in schema['entities']:
        for sql in [ent['createSql'], *[idx['createSql'] for idx in ent['indices']]]:
            db.execute(sql.replace('${TABLE_NAME}', ent['tableName']))
    for sql in schema['setupQueries']:
        db.execute(sql)
    db.execute('PRAGMA user_version=2')
    rows = {'Bookmark': ('sample-local','Restore fixture'), 'Lesson': ('sample-local','Restore fixture',137,1000),
            'CaptionTrack': ('sample-local','en',0,'ttml'), 'Cue': ('sample-local','en',0,0,9000,'Sample ticket.'),
            'Card': (7,'sample-local','Restore fixture',0,9000,'Sample ticket.',7,13,'fixture',20500),
            'ReviewState': (7,20501,1,1,2.5,1), 'ReviewEvent': (9,7,0,5,20500,1000)}
    for t, row in rows.items():
        db.execute('INSERT INTO '+t+' VALUES ('+','.join('?'*len(row))+')', row)
    db.commit()
    db.close()
    cache = source/'no_backup/en-vi-72c1f2a1.sqlite'
    cache.parent.mkdir()
    with gzip.open(ROOT/'app/src/main/assets/dictionary/en-vi.archive','rb') as src, cache.open('wb') as dest:
        shutil.copyfileobj(src,dest)
    output = p/'out.bin'
    assert convert(source,output)[0] == [1]*7+[0]
    assert output.read_bytes() == gold.read_bytes()
    child = source/'code_cache/unexpected'
    child.write_bytes(b'not supported')
    try:
        convert(source,p/'bad-dir.bin')
    except ValueError:
        assert not (p/'bad-dir.bin').exists()
    else:
        raise AssertionError("Unsupported cache contents accepted")
    child.unlink()
    cache.write_bytes(b'invalid cache')
    try:
        convert(source,p/'bad.bin')
    except ValueError:
        assert not (p/'bad.bin').exists()
    else:
        raise AssertionError("Unrecognized cache accepted")

# Version 3 adds followed channels. They are not learning data, so the document is unchanged.
with tempfile.TemporaryDirectory() as tmp:
    p = Path(tmp)
    source = p/'fixture'
    (source/'databases').mkdir(parents=True)
    schema = json.loads((ROOT/'app/schemas/org.openlearntube.StudyDb/3.json').read_text())['database']
    db = sqlite3.connect(source/'databases/study.db')
    for ent in schema['entities']:
        for sql in [ent['createSql'], *[idx['createSql'] for idx in ent['indices']]]:
            db.execute(sql.replace('${TABLE_NAME}', ent['tableName']))
    for sql in schema['setupQueries']:
        db.execute(sql)
    db.execute('PRAGMA user_version=3')
    for t, row in rows.items():
        db.execute('INSERT INTO '+t+' VALUES ('+','.join('?'*len(row))+')', row)
    db.execute("INSERT INTO Channel VALUES ('UCHaHD477h-FeBbVh9Sh7syA','BBC Learning English',NULL,1,NULL,0)")
    db.execute("INSERT INTO FeedVideo VALUES ('nymoLQzsrsA','UCHaHD477h-FeBbVh9Sh7syA','Weather words',244,2,1,0,3)")
    db.commit()
    db.close()
    output = p/'out.bin'
    assert convert(source,output)[0] == [1]*7+[0]
    assert output.read_bytes() == gold.read_bytes()

# Version 4 adds word timing heard on the device. It can be heard again, so it is not copied either.
with tempfile.TemporaryDirectory() as tmp:
    p = Path(tmp)
    source = p/'fixture'
    (source/'databases').mkdir(parents=True)
    schema = json.loads((ROOT/'app/schemas/org.openlearntube.StudyDb/4.json').read_text())['database']
    db = sqlite3.connect(source/'databases/study.db')
    for ent in schema['entities']:
        for sql in [ent['createSql'], *[idx['createSql'] for idx in ent['indices']]]:
            db.execute(sql.replace('${TABLE_NAME}', ent['tableName']))
    for sql in schema['setupQueries']:
        db.execute(sql)
    db.execute('PRAGMA user_version=4')
    for t, row in rows.items():
        db.execute('INSERT INTO '+t+' VALUES ('+','.join('?'*len(row))+')', row)
    db.execute("INSERT INTO WordTiming VALUES ('nymoLQzsrsA','en','source','m.gguf@e6ea048e799a',1,'ab','[]')")
    db.commit()
    db.close()
    output = p/'out.bin'
    assert convert(source,output)[0] == [1]*7+[0]
    assert output.read_bytes() == gold.read_bytes()
    # A version this converter does not know is refused, even with a matching identity.
    db = sqlite3.connect(source/'databases/study.db')
    db.execute("ALTER TABLE Card ADD COLUMN note TEXT NOT NULL DEFAULT ''")
    db.execute("UPDATE room_master_table SET identity_hash='c850c7157a908ee61fd7c33b12f985fc' WHERE id=42")
    db.execute('PRAGMA user_version=5')
    db.commit()
    convert(source,p/'empty.bin')
    assert (p/'empty.bin').read_bytes() == gold.read_bytes()
    db.execute("UPDATE Card SET note='Ghi chú'")
    db.commit()
    convert(source,p/'notes.bin')
    wire=(p/'notes.bin').read_bytes()
    assert wire.startswith(b"OLTR\x01\x05") and "Ghi chú".encode() in wire
    db.execute('PRAGMA user_version=6')
    db.commit()
    db.close()
    try:
        convert(source,p/'future.bin')
    except ValueError:
        assert not (p/'future.bin').exists()
    else:
        raise AssertionError("Unknown schema version accepted")
print("study restore checks passed")
