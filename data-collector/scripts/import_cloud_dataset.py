"""Import local prepared data through SSH using refreshable EC2 role credentials."""
import argparse
import base64
import json
import socket
import subprocess
import time
from pathlib import Path

import boto3
import botocore.session
from botocore.config import Config
from botocore.credentials import RefreshableCredentials
import psycopg

from import_prepared_dataset import run, TABLES
from validate_prepared_dataset import rows_file
from verify_local_import import verify


def remote(ssh, code):
    encoded = base64.b64encode(code.encode()).decode()
    command = "python3 -c \"import base64;exec(base64.b64decode('" + encoded + "'))\""
    result = subprocess.run(ssh + [command], capture_output=True, text=True, timeout=45)
    if result.returncode:
        raise RuntimeError('SSH remote check failed: ' + result.stderr[-800:])
    return json.loads(result.stdout)


ROLE_CODE = '''
import urllib.request,json
base='http://169.254.169.254/latest/'
token=urllib.request.urlopen(urllib.request.Request(base+'api/token',method='PUT',headers={'X-aws-ec2-metadata-token-ttl-seconds':'60'}),timeout=5).read().decode()
def get(path):
 return urllib.request.urlopen(urllib.request.Request(base+path,headers={'X-aws-ec2-metadata-token':token}),timeout=5).read().decode()
role=get('meta-data/iam/security-credentials/').strip()
c=json.loads(get('meta-data/iam/security-credentials/'+role))
print(json.dumps(dict(access_key=c['AccessKeyId'],secret_key=c['SecretAccessKey'],token=c['Token'],expiry_time=c['Expiration'])))
'''


def main(args):
    dataset=args.dataset.resolve()
    source=args.source.resolve()
    output=args.output.resolve()
    output.mkdir(parents=True,exist_ok=True)
    ssh=['ssh','-i',str(args.key),'-o','BatchMode=yes','-o','ConnectTimeout=15',args.host]
    values=remote(ssh,'''from pathlib import Path
import json
v={}
for line in (Path.home()/'ecommerce/.env').read_text().splitlines():
 if '=' in line and not line.lstrip().startswith('#'):
  k,x=line.split('=',1);v[k.strip()]=x.strip().strip('"').strip("'")
print(json.dumps({k:v[k] for k in ['POSTGRES_DB','POSTGRES_USER','POSTGRES_PASSWORD','S3_REGION','S3_BUCKET']}))
''')
    session=botocore.session.get_session()
    session._credentials=RefreshableCredentials.create_from_metadata(
        metadata=remote(ssh,ROLE_CODE),refresh_using=lambda:remote(ssh,ROLE_CODE),method='ec2-role-via-ssh')
    session.set_config_variable('region',values['S3_REGION'])
    s3=boto3.Session(botocore_session=session).client('s3',
        endpoint_url=f"https://s3.{values['S3_REGION']}.amazonaws.com",config=Config(
        max_pool_connections=args.workers+4,
        retries={'total_max_attempts':12,'mode':'standard'},
        connect_timeout=15,read_timeout=60,tcp_keepalive=True,signature_version='s3v4'))
    s3.head_bucket(Bucket=values['S3_BUCKET'])
    print('AWS S3 access verified:',values['S3_BUCKET'],values['S3_REGION'],flush=True)
    # Refuse to attach to an unrelated listener on the requested tunnel port.
    with socket.socket() as probe:
        probe.bind(('127.0.0.1',args.port))
    tunnel=subprocess.Popen(ssh[:-1]+['-o','ExitOnForwardFailure=yes','-o','ServerAliveInterval=30',
        '-o','ServerAliveCountMax=3','-N','-L',f'127.0.0.1:{args.port}:127.0.0.1:5432',args.host],
        stdout=subprocess.DEVNULL,stderr=subprocess.PIPE)
    try:
        for _ in range(100):
            if tunnel.poll() is not None:
                raise RuntimeError('SSH tunnel exited before connecting')
            try:
                with socket.create_connection(('127.0.0.1',args.port),timeout=1):break
            except OSError:time.sleep(.2)
        else:raise RuntimeError('SSH tunnel timeout')
        env={'DB_URL':f"jdbc:postgresql://127.0.0.1:{args.port}/{values['POSTGRES_DB']}",
             'DB_USERNAME':values['POSTGRES_USER'],'DB_PASSWORD':values['POSTGRES_PASSWORD'],
             'S3_REGION':values['S3_REGION'],'S3_BUCKET':values['S3_BUCKET'],
             'S3_ENDPOINT':s3.meta.endpoint_url}
        with psycopg.connect(env['DB_URL'].removeprefix('jdbc:'),user=env['DB_USERNAME'],password=env['DB_PASSWORD']) as db:
            migrations=db.execute('SELECT version,success FROM flyway_schema_history WHERE version IS NOT NULL').fetchall()
            if not all(ok for _,ok in migrations) or not {'1','2','3','4','5'} <= {v for v,_ in migrations}:
                raise RuntimeError('Required schema migrations missing or failed')
            counts={table:db.execute('SELECT count(*) FROM '+table).fetchone()[0] for _,table,_,_ in TABLES}
            print('Database preflight:',json.dumps(counts),flush=True)
            if any(counts.values()) and db.execute("SELECT to_regclass('etl.completed')").fetchone()[0] is None:
                raise RuntimeError('Target contains data without an import checkpoint')
        if args.verify_only:
            verify(output,None,cloud={'env':env,'s3':s3})
            return
        inventory=[] if args.skip_source_inventory else rows_file(dataset/'image_files.jsonl')
        for index,row in enumerate(inventory,1):
            path=(source/row['sourcePath']).resolve()
            if not path.is_relative_to(source) or not path.is_file():
                raise RuntimeError('Source image missing or unsafe: '+row['sourcePath'])
            if index % 10000 == 0:
                print('Checked source images',index,flush=True)
        print('Source inventory already checked' if args.skip_source_inventory else 'All source image paths verified',flush=True)
        if args.preflight_only:return
        run(dataset,None,args.workers,cloud={'env':env,'s3':s3,'source':source,'output':output})
        verify(output,None,cloud={'env':env,'s3':s3})
    finally:
        tunnel.terminate()
        try:tunnel.wait(timeout=10)
        except subprocess.TimeoutExpired:tunnel.kill()


if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--dataset',type=Path,required=True)
    p.add_argument('--source',type=Path,required=True)
    p.add_argument('--output',type=Path,required=True)
    p.add_argument('--key',type=Path,required=True)
    p.add_argument('--host',required=True)
    p.add_argument('--port',type=int,default=25432)
    p.add_argument('--workers',type=int,default=12)
    p.add_argument('--preflight-only',action='store_true')
    p.add_argument('--verify-only',action='store_true')
    p.add_argument('--skip-source-inventory',action='store_true',help='Use after a successful preflight; each upload still verifies file SHA-256')
    main(p.parse_args())
