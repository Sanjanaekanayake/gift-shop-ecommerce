package giftshop.media;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.IntConsumer;

/**
 * The media module's entry point for other modules: checks and stores an uploaded image,
 * builds its public URL and removes images that are no longer used.
 */
@Service
public class ImageUploads {

    /** Public URLs are served by {@link MediaController}. */
    static final String PUBLIC_PATH = "/api/v1/media/";

    private static final Logger log = LoggerFactory.getLogger(ImageUploads.class);

    private final ImageStorage storage;
    private final ImageReencoder reencoder;
    private final long maxUploadBytes;

    ImageUploads(ImageStorage storage, MediaProperties properties) {
        this.storage = storage;
        this.reencoder = new ImageReencoder(properties.maxSourcePixelsSide(), properties.maxStoredPixelsSide());
        this.maxUploadBytes = properties.maxUploadBytes();
    }

    /**
     * Validates and re-encodes the upload, then stores it under a new random key in {@code folder}.
     *
     * @return the storage key, to be saved with the record that uses the image
     * @throws InvalidImageException with a message for the admin when the file is not accepted
     */
    public String store(MultipartFile upload, String folder) {
        if (upload == null || upload.isEmpty()) {
            throw new InvalidImageException("Choose an image to upload.");
        }
        if (upload.getSize() > maxUploadBytes) {
            throw new InvalidImageException("The image is larger than 5 MB.");
        }
        byte[] content;
        try {
            content = upload.getBytes();
        } catch (IOException failure) {
            throw new UncheckedIOException("Could not read the uploaded file", failure);
        }
        ImageReencoder.EncodedImage image = reencoder.reencode(content);
        String key = ImageKeys.newKey(folder, image.format().extension);
        storage.save(key, image.content());
        log.info("Stored image {} ({} bytes uploaded, {} bytes stored)", key, content.length, image.content().length);
        // If the database change that should point at this image fails, nothing will ever use it.
        afterTransaction(status -> {
            if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                deleteQuietly(key);
            }
        });
        return key;
    }

    /**
     * Removes an image once the current transaction commits (immediately when there is none),
     * so a failed save never leaves a record pointing at a deleted file.
     */
    public void deleteAfterCommit(String key) {
        if (key == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            afterTransaction(status -> {
                if (status == TransactionSynchronization.STATUS_COMMITTED) {
                    deleteQuietly(key);
                }
            });
        } else {
            deleteQuietly(key);
        }
    }

    private static void afterTransaction(IntConsumer onCompletion) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    onCompletion.accept(status);
                }
            });
        }
    }

    private void deleteQuietly(String key) {
        if (key == null) {
            return;
        }
        try {
            storage.delete(key);
        } catch (RuntimeException failure) {
            log.warn("Could not delete image {}: {}", key, failure.getMessage());
        }
    }

    /** The URL browsers load the image from, or null when there is no image. */
    public static String publicUrl(String key) {
        return key == null ? null : PUBLIC_PATH + key;
    }
}
