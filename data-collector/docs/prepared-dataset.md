# Prepared Tiki demo data

This is offline data preparation, not a database/S3 import pipeline.
The original `dataset/tiki-public` is read-only input. Outputs go into a separate,
new `dataset/prepared-tiki-public` directory. An existing output is never overwritten.

```powershell
.\.venv\Scripts\python.exe scripts/prepare_import_dataset.py --source dataset/tiki-public --output dataset/prepared-tiki-public
.\.venv\Scripts\python.exe scripts/validate_prepared_dataset.py dataset/prepared-tiki-public
```

Rules:

- Exclude products missing shop/category references and exclude their dependent variants/reviews.
- Keep full descriptions/comments; backend migration V5 uses TEXT.
- Keep the first variant for identical product/options. Add a default variant using
  the product price and images when the product has no retained variants.
- Generate stable demo SKUs in prepared-record order. Inventory is synthetic:
  1,000 on hand and zero reserved per variant, independent of public sold counts.
- Create distinct synthetic owners, addresses, join dates and ACTIVE shop status.
- Reviews preserve public text, rating and UTC time. Their buyer, checkout,
  completed order, order item and successful COD payment are synthetic context,
  not evidence of a real purchase. Demo snapshots use the selected variant's
  observed price, one unit, zero discounts and zero shipping.
- Synthetic users have NULL passwords, USER roles and empty carts. Local login
  is disabled. Role names resolve through migration V4; role IDs are not assumed.
- Image occurrences keep their order and duplicates. Missing/unindexed downloads
  are omitted. Binary files remain in the original dataset, without extra copies.
- `image_uploads.jsonl` contains completed upload metadata; `image_files.jsonl`
  maps upload IDs and final keys to original local files and SHA-256 checksums.
  The same binary may have separate upload records/keys for different owners,
  preserving the backend ownership rules and unique final keys.
- IDs are local to the prepared dataset. Future ETL must map these IDs, apply
  source namespaces and resolve roles against the target database.
- `excluded_*.jsonl` records skipped source IDs and reasons. Source JSONL files
  are checked for size/mtime changes while preparation is running.

`preparation-report.json` describes generation and provenance.
`validation-report.json` independently checks output keys, references, required
relationships, options/SKU uniqueness, image ownership, money and review timing.
No database, image upload or payment gateway is contacted.
