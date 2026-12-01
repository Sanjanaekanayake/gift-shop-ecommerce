package giftshop.media;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Keeps images as files under {@code giftshop.media.local-folder}. */
@Component
class LocalFolderImageStorage implements ImageStorage {

    private final Path root;

    LocalFolderImageStorage(MediaProperties properties) {
        this.root = properties.localFolder().toAbsolutePath().normalize();
    }

    @Override
    public void save(String key, byte[] content) {
        Path target = pathFor(key);
        try {
            Files.createDirectories(target.getParent());
            Path partial = Files.createTempFile(target.getParent(), "upload-", ".partial");
            Files.write(partial, content);
            Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException failure) {
            throw new UncheckedIOException("Could not save image " + key, failure);
        }
    }

    @Override
    public Optional<Resource> load(String key) {
        Path file = pathFor(key);
        return Files.isRegularFile(file) ? Optional.of(new FileSystemResource(file)) : Optional.empty();
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(pathFor(key));
        } catch (IOException failure) {
            throw new UncheckedIOException("Could not delete image " + key, failure);
        }
    }

    private Path pathFor(String key) {
        if (!ImageKeys.isValid(key)) {
            throw new IllegalArgumentException("Not an image key: " + key);
        }
        Path file = root.resolve(key).normalize();
        if (!file.startsWith(root)) {
            throw new IllegalArgumentException("Image key leaves the storage folder: " + key);
        }
        return file;
    }
}
