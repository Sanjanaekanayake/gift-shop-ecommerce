package giftshop.media;

import org.springframework.core.io.Resource;

import java.util.Optional;

/**
 * Where uploaded images are kept. Development uses a local folder; production will use
 * Cloudflare R2 through another implementation of this interface.
 * Keys look like {@code categories/3f2a9c...e1.jpg}.
 */
public interface ImageStorage {

    void save(String key, byte[] content);

    Optional<Resource> load(String key);

    void delete(String key);
}
