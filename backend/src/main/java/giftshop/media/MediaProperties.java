package giftshop.media;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * @param localFolder         folder for uploaded images in development (gitignored)
 * @param maxUploadBytes      largest accepted upload
 * @param maxSourcePixelsSide largest accepted width or height of the uploaded picture
 * @param maxStoredPixelsSide pictures are scaled down so their longest side is at most this
 */
@ConfigurationProperties("giftshop.media")
record MediaProperties(Path localFolder, long maxUploadBytes, int maxSourcePixelsSide, int maxStoredPixelsSide) {
}
