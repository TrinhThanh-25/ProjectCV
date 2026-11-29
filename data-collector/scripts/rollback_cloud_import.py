"""Remove the interrupted, image-only cloud batch and restore its empty DB sequences."""
import json
import socket
import sqlite3
import subprocess
import time
from pathlib import Path
import boto3
import botocore.session
from botocore.credentials import RefreshableCredentials
import psycopg
from psycopg import sql
from import_cloud_dataset import remote, ROLE_CODE, TABLES


def main():
    root=Path(__file__).resolve().parents[1]
    output=root/'dataset/cloud-import'
    ssh=['ssh','-i',str(Path.home()/'Downloads/trinhthanh-key.pem'),'-o','BatchMode=yes','-o','ConnectTimeout=15','ubuntu@54.153.177.126']
    env=remote(ssh,'''from pathlib import Path
import json
v={}
for l in (Path.home()/'ecommerce/.env').read_text().splitlines():
 if '=' in l and not l.lstrip().startswith('#'):
  k,x=l.split('=',1);v[k.strip()]=x.strip().strip('"').strip("'")
print(json.dumps({k:v[k] for k in ['POSTGRES_DB','POSTGRES_USER','POSTGRES_PASSWORD','S3_REGION','S3_BUCKET']}))
''')
    session=botocore.session.get_session()
    session._credentials=RefreshableCredentials.create_from_metadata(metadata=remote(ssh,ROLE_CODE),refresh_using=lambda:remote(ssh,ROLE_CODE),method='ec2-role-via-ssh')
    s3=boto3.Session(botocore_session=session).client('s3',region_name=env['S3_REGION'])
    port=25432
    with socket.socket() as probe:probe.bind(('127.0.0.1',port))
    tunnel=subprocess.Popen(ssh[:-1]+['-o','ExitOnForwardFailure=yes','-N','-L',f'127.0.0.1:{port}:127.0.0.1:5432',ssh[-1]],stdout=subprocess.DEVNULL,stderr=subprocess.PIPE)
    try:
        for _ in range(100):
            if tunnel.poll() is not None:raise RuntimeError('Tunnel failed')
            try:
                with socket.create_connection(('127.0.0.1',port),timeout=1):break
            except OSError:time.sleep(.2)
        with psycopg.connect(host='127.0.0.1',port=port,dbname=env['POSTGRES_DB'],user=env['POSTGRES_USER'],password=env['POSTGRES_PASSWORD'],autocommit=True) as db:
            assert db.execute("SELECT pg_try_advisory_lock(hashtext('projectcv-offline-etl'))").fetchone()[0], 'Importer is still running'
            batches=db.execute('SELECT DISTINCT batch FROM etl.id_map').fetchall()
            assert len(batches)==1, 'Expected exactly one interrupted batch'
            batch=batches[0][0]
            assert len(batch)==64 and all(c in '0123456789abcdef' for c in batch)
            counts={table:db.execute(sql.SQL('SELECT count(*) FROM {}').format(sql.Identifier(table))).fetchone()[0] for _,table,_,_ in TABLES}
            assert not any(counts.values()), 'Business rows exist; require a targeted row rollback instead'
            assert db.execute('SELECT count(*) FROM etl.completed').fetchone()[0]==0
            prefix=f'images/etl/{batch[:16]}/'
            report={'batch':batch,'bucket':env['S3_BUCKET'],'prefix':prefix,'databaseCounts':counts,'status':'STARTED'}
            (output/'rollback-report.json').write_text(json.dumps(report,indent=2))
            print('Confirmed image-only batch',batch,'prefix',prefix,flush=True)
            removed=0
            versioned=s3.get_bucket_versioning(Bucket=env['S3_BUCKET']).get('Status') in ('Enabled','Suspended')
            if versioned:
                pages=s3.get_paginator('list_object_versions').paginate(Bucket=env['S3_BUCKET'],Prefix=prefix)
            else:
                pages=s3.get_paginator('list_objects_v2').paginate(Bucket=env['S3_BUCKET'],Prefix=prefix)
            for page in pages:
                entries=page.get('Versions',[])+page.get('DeleteMarkers',[]) if versioned else page.get('Contents',[])
                objects=[{k:o[k] for k in ('Key','VersionId') if k in o} for o in entries]
                assert all(o['Key'].startswith(prefix) for o in objects)
                for offset in range(0,len(objects),1000):
                    result=s3.delete_objects(Bucket=env['S3_BUCKET'],Delete={'Objects':objects[offset:offset+1000],'Quiet':True})
                    if result.get('Errors'):raise RuntimeError('S3 deletion failed: '+str(result['Errors']))
                    removed+=len(objects[offset:offset+1000])
                print('Removed S3 entries',removed,flush=True)
            assert not s3.list_objects_v2(Bucket=env['S3_BUCKET'],Prefix=prefix,MaxKeys=1).get('Contents')
            if versioned:
                check=s3.list_object_versions(Bucket=env['S3_BUCKET'],Prefix=prefix,MaxKeys=1)
                assert not check.get('Versions') and not check.get('DeleteMarkers')
            with db.transaction():
                for _,table,_,_ in TABLES:
                    sequence=db.execute('SELECT pg_get_serial_sequence(%s,%s)',(table,'id')).fetchone()[0]
                    if sequence:db.execute('SELECT setval(%s::regclass,1,false)',(sequence,))
                db.execute('DROP TABLE etl.completed')
                db.execute('DROP TABLE etl.id_map')
                db.execute('DROP SCHEMA etl')
            checkpoint=output/'s3-import-checkpoint.sqlite'
            if checkpoint.exists():
                with sqlite3.connect(checkpoint) as local:
                    local.execute('DELETE FROM uploaded WHERE batch=? AND bucket=?',(batch,env['S3_BUCKET']))
            report.update(status='ROLLED_BACK',deletedS3Entries=removed,remainingS3Objects=0,databaseRestoredEmpty=True,etlSchemaRemoved=True,sequencesReset=True,finishedAt=time.strftime('%Y-%m-%dT%H:%M:%SZ',time.gmtime()))
            (output/'rollback-report.json').write_text(json.dumps(report,indent=2))
            print(json.dumps(report,indent=2),flush=True)
    finally:
        tunnel.terminate()
        try:tunnel.wait(timeout=10)
        except subprocess.TimeoutExpired:tunnel.kill()

if __name__=='__main__':main()
