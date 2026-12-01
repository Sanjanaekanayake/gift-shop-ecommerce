package giftshop.media;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImageReencoderTests {

    private final ImageReencoder reencoder = new ImageReencoder(6000, 1600);

    @Test
    void scalesLargeJpegsDownToTheStoredSize() throws IOException {
        byte[] upload = picture("jpg", 3200, 2000, BufferedImage.TYPE_INT_RGB);

        ImageReencoder.EncodedImage stored = reencoder.reencode(upload);

        BufferedImage result = decode(stored.content());
        assertThat(stored.format()).isEqualTo(ImageReencoder.ImageFormat.JPEG);
        assertThat(result.getWidth()).isEqualTo(1600);
        assertThat(result.getHeight()).isEqualTo(1000);
    }

    @Test
    void keepsSmallPicturesAtTheirSize() throws IOException {
        BufferedImage result = decode(reencoder.reencode(picture("jpg", 300, 200, BufferedImage.TYPE_INT_RGB)).content());

        assertThat(result.getWidth()).isEqualTo(300);
        assertThat(result.getHeight()).isEqualTo(200);
    }

    @Test
    void dropsAnythingHiddenAfterThePicture() throws IOException {
        byte[] hidden = "<script>alert(1)</script>".getBytes(StandardCharsets.US_ASCII);
        byte[] upload = concat(picture("jpg", 120, 80, BufferedImage.TYPE_INT_RGB), hidden);

        byte[] stored = reencoder.reencode(upload).content();

        assertThat(new String(stored, StandardCharsets.ISO_8859_1)).doesNotContain("<script>");
    }

    @Test
    void turnsSidewaysPhonePhotosUpright() throws IOException {
        byte[] jpeg = picture("jpg", 400, 200, BufferedImage.TYPE_INT_RGB);
        byte[] rotatedRight = withExifOrientation(jpeg, 6);

        BufferedImage result = decode(reencoder.reencode(rotatedRight).content());

        assertThat(result.getWidth()).isEqualTo(200);
        assertThat(result.getHeight()).isEqualTo(400);
    }

    @Test
    void keepsPngTransparency() throws IOException {
        byte[] upload = picture("png", 50, 50, BufferedImage.TYPE_INT_ARGB);

        ImageReencoder.EncodedImage stored = reencoder.reencode(upload);

        assertThat(stored.format()).isEqualTo(ImageReencoder.ImageFormat.PNG);
        int transparentCorner = decode(stored.content()).getRGB(0, 0);
        assertThat(transparentCorner >>> 24).isZero();
    }

    @Test
    void refusesFilesThatAreNotJpegOrPng() {
        byte[] gif = "GIF89a....".getBytes(StandardCharsets.US_ASCII);
        byte[] text = "just some text".getBytes(StandardCharsets.US_ASCII);

        assertThatThrownBy(() -> reencoder.reencode(gif)).isInstanceOf(InvalidImageException.class)
                .hasMessage("Please upload a JPEG or PNG image.");
        assertThatThrownBy(() -> reencoder.reencode(text)).isInstanceOf(InvalidImageException.class);
    }

    @Test
    void refusesBrokenPictures() throws IOException {
        byte[] truncated = Arrays.copyOf(picture("png", 100, 100, BufferedImage.TYPE_INT_RGB), 40);

        assertThatThrownBy(() -> reencoder.reencode(truncated)).isInstanceOf(InvalidImageException.class)
                .hasMessageContaining("could not be read");
    }

    @Test
    void refusesPicturesWithTooManyPixelsBeforeDecodingThem() throws IOException {
        ImageReencoder strict = new ImageReencoder(100, 100);

        assertThatThrownBy(() -> strict.reencode(picture("png", 200, 50, BufferedImage.TYPE_INT_RGB)))
                .isInstanceOf(InvalidImageException.class)
                .hasMessageContaining("too large");
    }

    /** A picture with a transparent top-left corner (for ARGB) and a filled centre. */
    static byte[] picture(String format, int width, int height, int type) throws IOException {
        BufferedImage image = new BufferedImage(width, height, type);
        Graphics2D graphics = image.createGraphics();
        graphics.setColor(new Color(0x38, 0x22, 0x1f));
        graphics.fillRect(width / 4, height / 4, width / 2, height / 2);
        graphics.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(image, format, bytes);
        return bytes.toByteArray();
    }

    /** Inserts an EXIF block (big-endian TIFF with only the orientation tag) right after the JPEG start marker. */
    static byte[] withExifOrientation(byte[] jpeg, int orientation) {
        byte[] exif = {
                (byte) 0xFF, (byte) 0xE1, 0x00, 0x22,                 // APP1, length 34
                'E', 'x', 'i', 'f', 0x00, 0x00,
                'M', 'M', 0x00, 0x2A, 0x00, 0x00, 0x00, 0x08,          // TIFF header, first directory at 8
                0x00, 0x01,                                           // one entry
                0x01, 0x12, 0x00, 0x03, 0x00, 0x00, 0x00, 0x01,          // orientation, SHORT, count 1
                0x00, (byte) orientation, 0x00, 0x00,
                0x00, 0x00, 0x00, 0x00                                // no next directory
        };
        byte[] result = new byte[jpeg.length + exif.length];
        System.arraycopy(jpeg, 0, result, 0, 2);
        System.arraycopy(exif, 0, result, 2, exif.length);
        System.arraycopy(jpeg, 2, result, 2 + exif.length, jpeg.length - 2);
        return result;
    }

    private static BufferedImage decode(byte[] content) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(content));
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
