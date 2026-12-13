# ADR-0030: Public images through CloudFront, with URLs derived in `shared`

- Status: Accepted
- Date: 2026-12-01

## Context
Open decision 6 left public image delivery undecided: the bucket is private (security.md), and the choice was between public-read thumbnails and CloudFront. ADR-0022 added a constraint: `storefront` and `notification` are events-only and can't call `media`, so an image URL must be derivable from the image ID and configuration, and signed URLs are ruled out for public images.

The `media-upload` grilling (2026-12-01) decided that an Image has no purpose, and that every Image is stored as the same three WebP sizes under a fixed key, `images/{imageId}/{size}.webp`. So the URL can be a pure function of the ID. Every module that embeds Images needs that function. That includes the events-only ones, which may depend only on `shared`. But the `shared` row in architecture.md lists only types and says "No business logic".

## Decision
- **Delivery:** in `prod`, CloudFront with Origin Access Control serves the bucket's `images/` prefix. The bucket stays private, with no public bucket policy. `pending/` is never served. Locally and in tests, MinIO has an anonymous-read policy on `images/` only.
- **URL shape:** `{marketplace.images.public-base-url}/images/{imageId}/{size}.webp`, with `size` one of `full`, `md` and `sm`. Only the base URL differs between environments.
- **Where it's built:** `shared` holds `ImageUrls`, which builds the URLs from an ID and the `marketplace.images.public-base-url` property, and the image response record `{ id, urls: { full, md, sm } }`. Every module embeds Images through them. This is URL formatting, not business logic.
- architecture.md's `shared` row and security.md's uploads section are amended. Open decision 6 is deleted.

## Rejected alternatives
- **Public-read bucket policy on `images/`:** simpler and free of CloudFront, but it breaks "the bucket is private" for `prod`, and every image request hits S3 directly without an edge cache.
- **Caddy reverse-proxying S3:** image traffic would use the single VM's bandwidth and CPU.
- **Signed URLs:** ruled out by ADR-0022. Events-only modules can't ask `media` to sign them.
- **Each module builds the URL string itself:** the key layout and size names would be copied into every module and drift.
- **`ImageUrls` in `media`'s public API:** `storefront` and `notification` can't depend on `media`.

## Consequences
- Changing the key layout or the size names is a migration of every stored object and every client. Adding a size means generating it for every existing Image.
- `production-deploy` provisions the CloudFront distribution, Origin Access Control and the `pending/` lifecycle rule, and sets `marketplace.images.public-base-url` to the distribution's domain.
- A URL exists as soon as an ID exists, so a module must accept only confirmed Images (through `MediaApi.requireUsable`). A `PENDING` Image's URL would return 404 or 403.
