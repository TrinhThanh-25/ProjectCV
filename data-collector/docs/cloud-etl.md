# Cloud import through SSH

Run from the ProjectCV root with the existing ETL Python environment:

```powershell
Backend/demo/data-collector/.venv/Scripts/python.exe -u Backend/demo/data-collector/scripts/import_cloud_dataset.py --dataset Backend/demo/data-collector/dataset/prepared-tiki-public --source Backend/demo/data-collector/dataset/tiki-public --output Backend/demo/data-collector/dataset/cloud-import --key C:/Users/TrinhThanh/Downloads/trinhthanh-key.pem --host ubuntu@54.153.177.126 --workers 16
```

Add `--preflight-only` for S3 access, migration, database occupancy and source image path checks without importing. The image inventory check can take several minutes on Windows.

The wrapper reads only PostgreSQL and S3 settings from `~/ecommerce/.env` over SSH, in memory. It opens a private local port 25432 forwarded to PostgreSQL's server loopback port 5432. The server's EC2 role supplies temporary AWS credentials over the encrypted SSH connection; the SDK refreshes these credentials when needed. Credentials are not written into configuration, reports or command arguments. The EC2 instance must have an attached role with access to the configured bucket.

Images remain local and upload directly to AWS. The bucket must already exist. The cloud path does not create buckets or replace bucket CORS. Prepared JSONL files remain untouched. An explicit source root handles the relocated data-collector folder. Cloud reports and upload checkpoints are isolated in `dataset/cloud-import`; database mappings/checkpoints are stored in the target database's `etl` schema. Rerun the same command with unchanged prepared files to resume.

The loader uploads SHA-256-verified images before COPY transactions, preserving the existing ID mapping strategy. Table counts, S3 object counts, relational checks and five SHA-256/MIME/presigned GET round trips run before success is reported. Interrupted imports can contain uploaded objects and previously committed tables; they must be resumed rather than treated as complete.

Importing updates only the database and bucket selected by the remote configuration. It does not reconfigure backend deployment, IAM, bucket access policy, CORS or public serving. Container access to EC2 role credentials must be verified separately for backend runtime.
