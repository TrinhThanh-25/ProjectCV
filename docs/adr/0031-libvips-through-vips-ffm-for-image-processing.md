# ADR-0031: Images are processed with libvips through vips-ffm

- Status: Accepted
- Date: 2026-12-01

## Context
`media` turns an uploaded JPEG, PNG or WebP into three WebP sizes ([media-upload spec](../../.scratch/media-upload/spec.md)). A 5 MB JPEG can decode to a very large bitmap, so the library must read dimensions from the header, shrink while decoding, and stay light on the Java heap. Issue 01 was a spike: libvips through `vips-ffm`, or the fallback of ImageIO with TwelveMonkeys and a `webp-imageio` fork.

## Decision
- `ImageProcessor` (`media.internal.integration`) is implemented with libvips through `com.lopcode.vips-ffm:vips-ffm-core` (1.11.1), which uses the JDK's FFM API. No JNI and no extra Java image library.
- The native package `libvips42t64` MUST be present wherever the image processor runs:
  - **Docker image:** installed in the runtime stage (`apt-get install --no-install-recommends libvips42t64`). Checked on `eclipse-temurin:25-jre`, which installed libvips 8.18.
  - **CI:** installed before any step that runs tests (`pr.yml`). `ubuntu-latest` gives libvips 8.15.
  - **Dev machines:** `sudo apt install libvips42t64` on Debian and Ubuntu, `brew install vips` on macOS.
- The JVM runs with `--enable-native-access=ALL-UNNAMED` (Surefire and Failsafe through `argLine`, and the Docker entrypoint).
- vips-ffm blocks libvips' untrusted operations by default, so only the JPEG, PNG and WebP loaders run on uploaded bytes.
- Only `internal.integration` may use `app.photofox.vipsffm` (architecture.md rule 18).

## Rejected alternatives
- **ImageIO with TwelveMonkeys and `webp-imageio`:** pure Java, but it decodes the whole bitmap onto the heap (a 50 MP image is about 200 MB of pixels), has no shrink-on-load, and the WebP encoder is an unmaintained fork that bundles native code anyway. Kept as the fallback if libvips ever can't run.
- **Shelling out to `vips` or ImageMagick:** a process per Confirm, and ImageMagick's wide format support is a larger attack surface.

## Consequences
- The Docker image and CI carry one native package. The Dockerfile itself is written in `production-deploy`, which must include it.
- On a 50 MP JPEG the process peaked at 53 MB of Java heap and about 440 MB resident for the whole JVM (fixture generation included), in 0.45 s. The processing cap of 2 concurrent Confirms bounds the native memory.
- A libvips upgrade is an OS package upgrade. Both 8.15 and 8.18 pass the unit tests' behaviour.
