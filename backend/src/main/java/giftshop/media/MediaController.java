package giftshop.media;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Serves stored images publicly. Keys are random and never reused (a replaced image gets a new key),
 * so browsers may cache them for a year.
 */
@RestController
class MediaController {

    private final ImageStorage storage;

    MediaController(ImageStorage storage) {
        this.storage = storage;
    }

    @GetMapping(ImageUploads.PUBLIC_PATH + "{folder}/{fileName}")
    ResponseEntity<Resource> image(@PathVariable String folder, @PathVariable String fileName) {
        String key = folder + "/" + fileName;
        if (!ImageKeys.isValid(key)) {
            return ResponseEntity.notFound().build();
        }
        return storage.load(key)
                .map(image -> ResponseEntity.ok()
                        .contentType(key.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                        .body(image))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
