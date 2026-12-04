package giftshop.media;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * @param localFolder         folder for uploaded images when R2 is not configured (development, gitignored)
 * @param maxUploadBytes      largest accepted upload
 * @param maxSourcePixelsSide largest accepted width or height of the uploaded picture
 * @param maxStoredPixelsSide pictures are scaled down so their longest side is at most this
 * @param r2                  Cloudflare R2 bucket for production; used when its bucket is set
 */
@ConfigurationProperties("giftshop.media")
record MediaProperties(Path localFolder, long maxUploadBytes, int maxSourcePixelsSide, int maxStoredPixelsSide,
        R2 r2) {

    /** @param endpoint e.g. https://&lt;account id&gt;.r2.cloudflarestorage.com */
    record R2(String bucket, String endpoint, String accessKeyId, String secretAccessKey) {

        boolean isConfigured() {
            return bucket != null && !bucket.isBlank();
        }
    }

    boolean usesR2() {
        return r2 != null && r2.isConfigured();
    }
}
