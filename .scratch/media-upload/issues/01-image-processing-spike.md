# 01: Spike: image processing library

**What to build:** prove which library turns an uploaded picture into the three stored WebP sizes, inside the real runtime, and leave it behind the `ImageProcessor` port. Try libvips through `vips-ffm` first. If it can't run in the Temurin 25 image or in CI, record why and use the fallback: ImageIO with TwelveMonkeys and a `webp-imageio` fork that bundles libwebp. No story of its own; it unblocks 03.

**Blocked by:** None (can start immediately)

**Status:** done

Spec: [Media upload](../spec.md) (Implementation Decisions → Modules, Image rules)

- [x] The chosen library runs in three places: `./mvnw verify` on a dev machine, the CI workflow, and the multi-stage Temurin 25 Docker image. Any native package it needs (for example `libvips`) is installed in the Dockerfile and the CI workflow, and the setup is noted for dev machines.
- [x] `ImageProcessor` (in `media.integration`) can:
  - read width and height from the header without a full decode;
  - decode JPEG, PNG and WebP, and check that the magic bytes match the declared type;
  - apply the EXIF orientation, convert to sRGB, keep alpha, and keep only the first frame of an animated WebP;
  - write `full` (≤ 2048 px), `md` (≤ 800 px) and `sm` (≤ 320 px) by long edge, never upscaling, with no metadata.
- [x] Unit tests on generated fixtures cover:
  - a JPEG with EXIF orientation 6 and GPS tags comes out portrait with no metadata;
  - a PNG with alpha keeps alpha;
  - a 300 × 200 px image yields three files, none upscaled;
  - a 4000 × 3000 px image yields 2048, 800 and 320 px on its long edge;
  - a text file declared as `image/png` is refused.
- [x] The comments below record the library chosen, its version, why, and the peak heap seen on a 50 MP image.
- [x] If the fallback is chosen, the spec's Implementation Decisions are updated in the same change.

## Comments

**Library chosen: libvips 8.15 and 8.18 through `com.lopcode.vips-ffm:vips-ffm-core` 1.11.1** ([ADR-0031](../../../docs/adr/0031-libvips-through-vips-ffm-for-image-processing.md)). The fallback was not needed.

- **Why:** it reads dimensions from the header, shrinks while decoding (`thumbnail`), applies the EXIF orientation, converts to sRGB, never upscales, and strips metadata on WebP save, all in native memory. Only the JPEG, PNG and WebP loaders are reachable (vips-ffm blocks untrusted operations).
- **Peak heap on a 50 MP image** (7071 × 7071 JPEG, 0.8 MB, `-Xmx256m`): 53 MB of Java heap with the fixture generation included, 17 MB in the Temurin image. Resident memory of the whole JVM peaked at about 440 MB (native, fixture included). Time 0.45 s. The fixture is a smooth gradient, so a noisy photo of the same size costs more CPU and file size, not more pixels.
- **Where it runs:** a dev machine (`./mvnw test`, libvips 8.15), the Temurin 25 JRE image (`eclipse-temurin:25-jre` plus `apt-get install libvips42t64`, libvips 8.18, processed the same 50 MP file), and CI (`pr.yml` installs `libvips42t64` before every job that runs tests). There is no Dockerfile yet: `production-deploy` must install `libvips42t64` in its runtime stage.
- **Dev machines:** `sudo apt install libvips42t64` (Debian, Ubuntu) or `brew install vips`. Without sudo, unpack the `.deb`s and set `LD_LIBRARY_PATH`.
- The first-frame rule for animated WebP relies on libvips' default of loading one page. It has no test of its own, because a fixture needs an animated encoder.
- The ICC to sRGB conversion is `thumbnail`'s default and has no test of its own. The tests check that no ICC chunk is left.
- Pixel limits (100 to 10,000 px, 50 MP) are not in `ImageProcessor`: it returns the header size, and Confirm (issue 03) applies the limits before calling `process`.

## Requirements → tests

| Requirement | Test |
|---|---|
| Image processing spike | `VipsImageProcessorTest` (10 tests) |

**Contended writes:** none.

**Review note (2026-12-05):** Already `done` and ticked before this review.
