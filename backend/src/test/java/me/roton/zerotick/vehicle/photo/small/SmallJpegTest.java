package me.roton.zerotick.vehicle.photo.small;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SmallJpegTest {
    private static final int START_OF_FRAME = 0xC0;

    @Test
    void becomesNarrowAndKeepsTheShape() throws IOException {
        byte[] photo = new ClassPathResource("storage/photo.jpg").getContentAsByteArray();

        byte[] small = SmallJpeg.of(photo);

        BufferedImage image = read(small);
        assertThat(image.getWidth()).isEqualTo(480);
        assertThat(image.getHeight()).isEqualTo(320);
        assertThat(small).hasSizeLessThan(40 * 1024);
    }

    @ParameterizedTest
    @CsvSource({"4000, 3000, 480, 360", "3000, 4000, 480, 640", "481, 300, 480, 299", "300, 200, 300, 200", "5000, 3, 480, 1"})
    void fitsAnyShape(int width, int height, int smallWidth, int smallHeight) throws IOException {
        BufferedImage image = read(SmallJpeg.of(jpeg(new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB))));

        assertThat(image.getWidth()).isEqualTo(smallWidth);
        assertThat(image.getHeight()).isEqualTo(smallHeight);
    }

    @ParameterizedTest
    @CsvSource({
        "1, RED, GREEN, BLUE, WHITE",
        "2, GREEN, RED, WHITE, BLUE",
        "3, WHITE, BLUE, GREEN, RED",
        "4, BLUE, WHITE, RED, GREEN",
        "5, RED, BLUE, GREEN, WHITE",
        "6, BLUE, RED, WHITE, GREEN",
        "7, WHITE, GREEN, BLUE, RED",
        "8, GREEN, WHITE, RED, BLUE"
    })
    void standsTheWayThePhoneWasHeld(
        int orientation, String topLeft, String topRight, String bottomLeft, String bottomRight
    ) throws IOException {
        BufferedImage image = read(SmallJpeg.of(turned(jpeg(corners(1200, 800)), orientation, ByteOrder.BIG_ENDIAN)));

        int width = image.getWidth();
        int height = image.getHeight();
        assertThat(width).isEqualTo(480);
        assertThat(height).isEqualTo(orientation < 5 ? 320 : 720);
        assertThat(color(image, width / 4, height / 4)).isEqualTo(topLeft);
        assertThat(color(image, width * 3 / 4, height / 4)).isEqualTo(topRight);
        assertThat(color(image, width / 4, height * 3 / 4)).isEqualTo(bottomLeft);
        assertThat(color(image, width * 3 / 4, height * 3 / 4)).isEqualTo(bottomRight);
    }

    @Test
    void understandsBothByteOrders() throws IOException {
        byte[] photo = jpeg(corners(1200, 800));

        assertThat(SmallJpeg.of(turned(photo, 6, ByteOrder.LITTLE_ENDIAN)))
            .isEqualTo(SmallJpeg.of(turned(photo, 6, ByteOrder.BIG_ENDIAN)));
    }

    @Test
    void brokenOrientationIsIgnored() throws IOException {
        byte[] photo = jpeg(corners(1200, 800));
        byte[] cut = withSegment(photo, "Exif\0\0MM".getBytes(StandardCharsets.ISO_8859_1));

        assertThat(SmallJpeg.of(cut)).isEqualTo(SmallJpeg.of(photo));
        assertThat(SmallJpeg.of(turned(photo, 77, ByteOrder.BIG_ENDIAN))).isEqualTo(SmallJpeg.of(photo));
    }

    @Test
    void hugePhotoIsRejectedByItsHeader() throws IOException {
        byte[] bomb = jpeg(new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB));
        int frame = find(bomb, START_OF_FRAME);
        ByteBuffer.wrap(bomb).putShort(frame + 5, (short) 60_000).putShort(frame + 7, (short) 60_000);

        assertThatThrownBy(() -> SmallJpeg.of(bomb)).isInstanceOf(IOException.class).hasMessageContaining("60000x60000");
    }

    @Test
    void onlyJpegIsDecoded() {
        byte[] webp = "RIFF\0\0\0\0WEBPVP8 ".getBytes(StandardCharsets.ISO_8859_1);

        assertThatThrownBy(() -> SmallJpeg.of(webp)).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> SmallJpeg.of(new byte[0])).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> SmallJpeg.of(encoded(new BufferedImage(16, 16, BufferedImage.TYPE_INT_RGB), "png")))
            .isInstanceOf(IOException.class);
    }

    private static BufferedImage corners(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        Color[] colors = {Color.RED, Color.GREEN, Color.BLUE, Color.WHITE};
        for (int i = 0; i < 4; i++) {
            graphics.setColor(colors[i]);
            graphics.fillRect(i % 2 * width / 2, i / 2 * height / 2, width / 2, height / 2);
        }
        graphics.dispose();
        return image;
    }

    private static String color(BufferedImage image, int x, int y) {
        Color color = new Color(image.getRGB(x, y));
        boolean red = color.getRed() > 128;
        boolean green = color.getGreen() > 128;
        if (red && green) {
            return "WHITE";
        }
        return red ? "RED" : green ? "GREEN" : "BLUE";
    }

    private static byte[] turned(byte[] jpeg, int orientation, ByteOrder order) {
        ByteBuffer exif = ByteBuffer.allocate(32);
        exif.put("Exif\0\0".getBytes(StandardCharsets.ISO_8859_1));
        exif.put((order == ByteOrder.BIG_ENDIAN ? "MM" : "II").getBytes(StandardCharsets.ISO_8859_1));
        exif.order(order).putShort((short) 42).putInt(8);
        exif.putShort((short) 1).putShort((short) 0x0112).putShort((short) 3).putInt(1);
        exif.putShort((short) orientation).putShort((short) 0).putInt(0);
        return withSegment(jpeg, exif.array());
    }

    private static byte[] withSegment(byte[] jpeg, byte[] content) {
        return ByteBuffer.allocate(jpeg.length + content.length + 4)
            .put(jpeg, 0, 2)
            .putShort((short) 0xFFE1).putShort((short) (content.length + 2)).put(content)
            .put(jpeg, 2, jpeg.length - 2)
            .array();
    }

    private static int find(byte[] jpeg, int marker) {
        for (int i = 0; i < jpeg.length - 1; i++) {
            if ((jpeg[i] & 0xFF) == 0xFF && (jpeg[i + 1] & 0xFF) == marker) {
                return i;
            }
        }
        throw new AssertionError("No marker");
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        return encoded(image, "jpeg");
    }

    private static byte[] encoded(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, format, out);
        return out.toByteArray();
    }

    private static BufferedImage read(byte[] jpeg) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(jpeg));
    }
}
