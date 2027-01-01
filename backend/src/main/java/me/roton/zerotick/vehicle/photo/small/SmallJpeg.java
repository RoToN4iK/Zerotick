package me.roton.zerotick.vehicle.photo.small;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

final class SmallJpeg {
    private static final int WIDTH = 480;
    private static final long MAX_PIXELS = 25_000_000;
    private static final float QUALITY = 0.75f;

    private SmallJpeg() {
    }

    static byte[] of(byte[] photo) throws IOException {
        Orientation orientation = Orientation.of(photo);
        BufferedImage small = shrink(decode(photo), orientation);

        return encode(orientation.apply(small));
    }

    private static BufferedImage decode(byte[] photo) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("jpeg").next();

        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(photo))) {
            reader.setInput(input);
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);

            // These come from the header. Nothing is unpacked yet, so a tiny file cannot fill the memory
            if ((long) width * height > MAX_PIXELS) {
                throw new IOException(String.format("Photo is too large: %dx%d", width, height));
            }

            // Skips pixels that a small picture does not need, a 12 MP photo takes 4 times less memory
            int step = Math.max(1, Math.min(width, height) / (WIDTH * 3));
            ImageReadParam param = reader.getDefaultReadParam();
            param.setSourceSubsampling(step, step, 0, 0);

            return reader.read(0, param);
        } finally {
            reader.dispose();
        }
    }

    private static BufferedImage shrink(BufferedImage image, Orientation orientation) {
        int shownWidth = orientation.isSideways() ? image.getHeight() : image.getWidth();
        double scale = Math.min(1, (double) WIDTH / shownWidth);
        int width = (int) Math.max(1, Math.round(image.getWidth() * scale));
        int height = (int) Math.max(1, Math.round(image.getHeight() * scale));

        // One big step would skip pixels and leave jagged edges
        while (image.getWidth() / 2 >= width && image.getHeight() / 2 >= height) {
            image = resize(image, image.getWidth() / 2, image.getHeight() / 2);
        }

        return resize(image, width, height);
    }

    private static BufferedImage resize(BufferedImage image, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(image, 0, 0, width, height, null);
        graphics.dispose();

        return result;
    }

    private static byte[] encode(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(QUALITY);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();

        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }

        return bytes.toByteArray();
    }
}
