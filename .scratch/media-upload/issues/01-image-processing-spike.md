# 01: Spike: image processing library

**What to build:** prove which library turns an uploaded picture into the three stored WebP sizes, inside the real runtime, and leave it behind the `ImageProcessor` port. Try libvips through `vips-ffm` first. If it can't run in the Temurin 25 image or in CI, record why and use the fallback: ImageIO with TwelveMonkeys and a `webp-imageio` fork that bundles libwebp. No story of its own; it unblocks 03.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

Spec: [Media upload](../spec.md) (Implementation Decisions → Modules, Image rules)

- [ ] The chosen library runs in three places: `./mvnw verify` on a dev machine, the CI workflow, and the multi-stage Temurin 25 Docker image. Any native package it needs (for example `libvips`) is installed in the Dockerfile and the CI workflow, and the setup is noted for dev machines.
- [ ] `ImageProcessor` (in `media.integration`) can:
  - read width and height from the header without a full decode;
  - decode JPEG, PNG and WebP, and check that the magic bytes match the declared type;
  - apply the EXIF orientation, convert to sRGB, keep alpha, and keep only the first frame of an animated WebP;
  - write `full` (≤ 2048 px), `md` (≤ 800 px) and `sm` (≤ 320 px) by long edge, never upscaling, with no metadata.
- [ ] Unit tests on generated fixtures cover:
  - a JPEG with EXIF orientation 6 and GPS tags comes out portrait with no metadata;
  - a PNG with alpha keeps alpha;
  - a 300 × 200 px image yields three files, none upscaled;
  - a 4000 × 3000 px image yields 2048, 800 and 320 px on its long edge;
  - a text file declared as `image/png` is refused.
- [ ] The comments below record the library chosen, its version, why, and the peak heap seen on a 50 MP image.
- [ ] If the fallback is chosen, the spec's Implementation Decisions are updated in the same change.

## Comments
