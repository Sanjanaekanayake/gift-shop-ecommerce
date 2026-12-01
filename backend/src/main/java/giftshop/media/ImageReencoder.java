package giftshop.media;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * Decodes an uploaded JPEG or PNG and writes a fresh copy: upright, at most
 * {@code maxStoredSide} pixels on its longest side and without any metadata (EXIF, GPS location,
 * comments) or bytes hidden after the picture.
 */
final class ImageReencoder {

    enum ImageFormat {
        JPEG("jpg", "image/jpeg"),
        PNG("png", "image/png");

        final String extension;
        final String contentType;

        ImageFormat(String extension, String contentType) {
            this.extension = extension;
            this.contentType = contentType;
        }

        static ImageFormat detect(byte[] content) {
            if (startsWith(content, 0xFF, 0xD8, 0xFF)) {
                return JPEG;
            }
            if (startsWith(content, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
                return PNG;
            }
            return null;
        }

        private static boolean startsWith(byte[] content, int... signature) {
            if (content.length < signature.length) {
                return false;
            }
            for (int index = 0; index < signature.length; index++) {
                if ((content[index] & 0xFF) != signature[index]) {
                    return false;
                }
            }
            return true;
        }
    }

    record EncodedImage(byte[] content, ImageFormat format) {
    }

    private static final float JPEG_QUALITY = 0.86f;

    private final int maxSourceSide;
    private final int maxStoredSide;

    ImageReencoder(int maxSourceSide, int maxStoredSide) {
        this.maxSourceSide = maxSourceSide;
        this.maxStoredSide = maxStoredSide;
    }

    EncodedImage reencode(byte[] upload) {
        ImageFormat format = ImageFormat.detect(upload);
        if (format == null) {
            throw new InvalidImageException("Please upload a JPEG or PNG image.");
        }
        BufferedImage source = decode(upload, format);
        int orientation = format == ImageFormat.JPEG ? ExifOrientation.of(upload) : ExifOrientation.UPRIGHT;
        BufferedImage upright = applyOrientation(source, orientation, format);
        BufferedImage resized = scaleDown(upright, format);
        return new EncodedImage(encode(resized, format), format);
    }

    private BufferedImage decode(byte[] upload, ImageFormat format) {
        Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName(format.name());
        if (!readers.hasNext()) {
            throw new IllegalStateException("No image reader for " + format);
        }
        ImageReader reader = readers.next();
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            reader.setInput(input, true, true);
            // Check the size from the header before decoding, so huge pictures never fill memory.
            int width = reader.getWidth(0);
            int height = reader.getHeight(0);
            if (width > maxSourceSide || height > maxSourceSide) {
                throw new InvalidImageException("The image is too large (" + width + " × " + height
                        + " pixels). Please use one at most " + maxSourceSide + " pixels wide and high.");
            }
            return reader.read(0);
        } catch (IOException | RuntimeException unreadable) {
            if (unreadable instanceof InvalidImageException tooLarge) {
                throw tooLarge;
            }
            throw new InvalidImageException("The image could not be read. Please save it again as JPEG or PNG.", unreadable);
        } finally {
            reader.dispose();
        }
    }

    private static BufferedImage applyOrientation(BufferedImage image, int orientation, ImageFormat format) {
        if (orientation == ExifOrientation.UPRIGHT) {
            return image;
        }
        int width = image.getWidth();
        int height = image.getHeight();
        double w = width;
        double h = height;
        // x' = m00*x + m01*y + m02, y' = m10*x + m11*y + m12 (constructor order: m00, m10, m01, m11, m02, m12)
        AffineTransform transform = switch (orientation) {
            case 2 -> new AffineTransform(-1.0, 0.0, 0.0, 1.0, w, 0.0);   // mirrored
            case 3 -> new AffineTransform(-1.0, 0.0, 0.0, -1.0, w, h);    // upside down
            case 4 -> new AffineTransform(1.0, 0.0, 0.0, -1.0, 0.0, h);   // mirrored upside down
            case 5 -> new AffineTransform(0.0, 1.0, 1.0, 0.0, 0.0, 0.0);  // mirrored, turned
            case 6 -> new AffineTransform(0.0, 1.0, -1.0, 0.0, h, 0.0);   // turned right
            case 7 -> new AffineTransform(0.0, -1.0, -1.0, 0.0, h, w);    // mirrored, turned
            case 8 -> new AffineTransform(0.0, -1.0, 1.0, 0.0, 0.0, w);   // turned left
            default -> new AffineTransform();
        };
        boolean sideways = orientation >= 5;
        BufferedImage upright = blankCanvas(sideways ? height : width, sideways ? width : height, format);
        Graphics2D graphics = upright.createGraphics();
        try {
            graphics.drawImage(image, transform, null);
        } finally {
            graphics.dispose();
        }
        return upright;
    }

    private BufferedImage scaleDown(BufferedImage image, ImageFormat format) {
        int width = image.getWidth();
        int height = image.getHeight();
        double scale = Math.min(1.0, (double) maxStoredSide / Math.max(width, height));
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));

        // Halve in steps first: one big bicubic step from a large picture looks grainy.
        BufferedImage current = image;
        while (current.getWidth() / 2 >= targetWidth && current.getHeight() / 2 >= targetHeight) {
            current = redraw(current, current.getWidth() / 2, current.getHeight() / 2, format);
        }
        // Always redraw once, so the stored copy never shares pixels or colour profile with the upload.
        return redraw(current, targetWidth, targetHeight, format);
    }

    private static BufferedImage redraw(BufferedImage image, int width, int height, ImageFormat format) {
        BufferedImage canvas = blankCanvas(width, height, format);
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics.drawImage(image, 0, 0, width, height, null);
        } finally {
            graphics.dispose();
        }
        return canvas;
    }

    private static BufferedImage blankCanvas(int width, int height, ImageFormat format) {
        if (format == ImageFormat.PNG) {
            return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB); // keeps transparency
        }
        BufferedImage canvas = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            graphics.setColor(Color.WHITE);
            graphics.fillRect(0, 0, width, height);
        } finally {
            graphics.dispose();
        }
        return canvas;
    }

    private static byte[] encode(BufferedImage image, ImageFormat format) {
        ImageWriter writer = ImageIO.getImageWritersByFormatName(format.name()).next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            if (format == ImageFormat.JPEG) {
                parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parameters.setCompressionQuality(JPEG_QUALITY);
            }
            writer.write(null, new IIOImage(image, null, null), parameters);
        } catch (IOException failure) {
            throw new IllegalStateException("Could not encode image", failure);
        } finally {
            writer.dispose();
        }
        return bytes.toByteArray();
    }
}
