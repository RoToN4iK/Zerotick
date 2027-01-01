package me.roton.zerotick.vehicle.photo.small;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Phones save a photo as the sensor saw it and write into EXIF how to turn it. Browsers do that, ImageIO does not.
 */
record Orientation(int value) {
    private static final Orientation NORMAL = new Orientation(1);
    private static final int START_OF_IMAGE = 0xFFD8;
    private static final int APP1 = 0xFFE1;
    private static final int START_OF_SCAN = 0xFFDA;
    private static final int EXIF = 0x45786966;
    private static final int LITTLE_ENDIAN = 0x4949;
    private static final int TAG = 0x0112;

    static Orientation of(byte[] jpeg) {
        try {
            return find(ByteBuffer.wrap(jpeg));
        } catch (BufferUnderflowException | IllegalArgumentException e) {
            return NORMAL;
        }
    }

    private static Orientation find(ByteBuffer jpeg) {
        if (unsigned(jpeg) != START_OF_IMAGE) {
            return NORMAL;
        }

        int marker = unsigned(jpeg);
        while (marker > 0xFF00 && marker != START_OF_SCAN) {
            int length = unsigned(jpeg) - 2;
            int next = jpeg.position() + length;

            if (marker == APP1 && length > 6 && jpeg.getInt() == EXIF) {
                jpeg.getShort();
                return read(jpeg.slice(jpeg.position(), length - 6));
            }

            jpeg.position(next);
            marker = unsigned(jpeg);
        }

        return NORMAL;
    }

    private static Orientation read(ByteBuffer tiff) {
        if (unsigned(tiff) == LITTLE_ENDIAN) {
            tiff.order(ByteOrder.LITTLE_ENDIAN);
        }

        tiff.getShort();
        tiff.position(tiff.getInt());

        for (int left = unsigned(tiff); left > 0; left--) {
            int tag = unsigned(tiff);
            tiff.getShort();
            tiff.getInt();
            int value = unsigned(tiff);
            tiff.getShort();

            if (tag == TAG) {
                return value >= 1 && value <= 8 ? new Orientation(value) : NORMAL;
            }
        }

        return NORMAL;
    }

    private static int unsigned(ByteBuffer buffer) {
        return Short.toUnsignedInt(buffer.getShort());
    }

    boolean isSideways() {
        return value >= 5;
    }

    BufferedImage apply(BufferedImage image) {
        if (value == 1) {
            return image;
        }

        int w = image.getWidth();
        int h = image.getHeight();
        AffineTransform turn = switch (value) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            default -> new AffineTransform(0, -1, 1, 0, 0, w);
        };

        BufferedImage result = new BufferedImage(isSideways() ? h : w, isSideways() ? w : h, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        graphics.drawImage(image, turn, null);
        graphics.dispose();

        return result;
    }
}
