package com.trinhthanh.marketplace.media.internal.integration;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;

/** Generated test pictures, and a small WebP reader that does not depend on the code under test. */
public final class ImageFixtures {

    private ImageFixtures() {}

    public static byte[] jpeg(int width, int height) {
        return encode(opaque(width, height), "jpg");
    }

    public static byte[] png(int width, int height) {
        return encode(opaque(width, height), "png");
    }

    /** A PNG whose left half is fully transparent. */
    public static byte[] pngWithAlpha(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(200, 30, 30, 255));
        g.fillRect(width / 2, 0, width - width / 2, height);
        g.dispose();
        return encode(image, "png");
    }

    /** A JPEG with an EXIF segment holding Orientation = {@code orientation} and a GPS latitude reference. */
    public static byte[] jpegWithExif(int width, int height, int orientation) {
        byte[] jpeg = jpeg(width, height);
        ByteBuffer tiff = ByteBuffer.allocate(8 + 30 + 18).order(ByteOrder.BIG_ENDIAN);
        tiff.put((byte) 'M').put((byte) 'M').putShort((short) 42).putInt(8);
        // IFD0: Orientation and a pointer to the GPS IFD at offset 38.
        tiff.putShort((short) 2);
        tiff.putShort((short) 0x0112)
                .putShort((short) 3)
                .putInt(1)
                .putShort((short) orientation)
                .putShort((short) 0);
        tiff.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(38);
        tiff.putInt(0);
        // GPS IFD: GPSLatitudeRef = "N".
        tiff.putShort((short) 1);
        tiff.putShort((short) 1)
                .putShort((short) 2)
                .putInt(2)
                .put((byte) 'N')
                .put((byte) 0)
                .putShort((short) 0);
        tiff.putInt(0);
        byte[] exif = "Exif\0\0".getBytes(StandardCharsets.ISO_8859_1);
        int segmentLength = 2 + exif.length + tiff.capacity();
        ByteBuffer out = ByteBuffer.allocate(jpeg.length + 2 + segmentLength);
        out.put(jpeg, 0, 2); // SOI
        out.put((byte) 0xFF).put((byte) 0xE1).putShort((short) segmentLength);
        out.put(exif).put(tiff.array());
        out.put(jpeg, 2, jpeg.length - 2);
        return out.array();
    }

    public static byte[] text() {
        return "this is not a picture".getBytes(StandardCharsets.UTF_8);
    }

    private static BufferedImage opaque(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(30, 90, 200));
        g.fillRect(0, 0, width, height);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, Math.max(1, width / 4), Math.max(1, height / 4));
        g.dispose();
        return image;
    }

    private static byte[] encode(BufferedImage image, String format) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(image, format, out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** What the RIFF container of a WebP file says. */
    public record Webp(int width, int height, boolean hasAlpha, java.util.List<String> chunks) {

        public static Webp read(byte[] bytes) {
            ByteBuffer b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
            if (!"RIFF".equals(fourcc(b, 0)) || !"WEBP".equals(fourcc(b, 8))) {
                throw new IllegalArgumentException("not a WebP file");
            }
            java.util.List<String> chunks = new java.util.ArrayList<>();
            int width = 0;
            int height = 0;
            boolean alpha = false;
            int pos = 12;
            while (pos + 8 <= bytes.length) {
                String id = fourcc(b, pos);
                int size = b.getInt(pos + 4);
                int data = pos + 8;
                chunks.add(id);
                switch (id) {
                    case "VP8X" -> {
                        alpha = (bytes[data] & 0x10) != 0;
                        width = 1 + (b.getShort(data + 4) & 0xFFFF) + ((bytes[data + 6] & 0xFF) << 16);
                        height = 1 + (b.getShort(data + 7) & 0xFFFF) + ((bytes[data + 9] & 0xFF) << 16);
                    }
                    case "VP8 " -> {
                        if (width == 0) {
                            width = b.getShort(data + 6) & 0x3FFF;
                            height = b.getShort(data + 8) & 0x3FFF;
                        }
                    }
                    case "VP8L" -> {
                        if (width == 0) {
                            int bits = b.getInt(data + 1);
                            width = (bits & 0x3FFF) + 1;
                            height = ((bits >> 14) & 0x3FFF) + 1;
                            alpha = ((bits >> 28) & 1) != 0;
                        }
                    }
                    default -> {}
                }
                pos = data + size + (size & 1);
            }
            return new Webp(width, height, alpha, chunks);
        }

        public boolean carriesMetadata() {
            return chunks.contains("EXIF") || chunks.contains("XMP ") || chunks.contains("ICCP");
        }

        public int longEdge() {
            return Math.max(width, height);
        }

        private static String fourcc(ByteBuffer b, int at) {
            byte[] id = new byte[4];
            b.get(at, id);
            return new String(id, StandardCharsets.ISO_8859_1);
        }
    }
}
