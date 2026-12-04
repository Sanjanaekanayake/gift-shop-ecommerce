package giftshop.media;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFolderImageStorageTests {

    @TempDir
    Path folder;

    @Test
    void savesLoadsAndDeletesImages() throws IOException {
        LocalFolderImageStorage storage = storageIn(folder);
        String key = ImageKeys.newKey("categories", "jpg");

        storage.save(key, new byte[] {1, 2, 3});

        assertThat(storage.load(key)).hasValueSatisfying(file -> {
            try {
                assertThat(file.getContentAsByteArray()).containsExactly(1, 2, 3);
            } catch (IOException failure) {
                throw new AssertionError(failure);
            }
        });
        storage.delete(key);
        assertThat(storage.load(key)).isEmpty();
    }

    @Test
    void refusesKeysThatCouldLeaveTheFolder() {
        LocalFolderImageStorage storage = storageIn(folder);

        assertThatThrownBy(() -> storage.load("../secrets/0123456789abcdef0123456789abcdef.jpg"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.save("categories/../../x.jpg", new byte[0]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void newKeysAreRandomAndValid() {
        String first = ImageKeys.newKey("categories", "png");
        String second = ImageKeys.newKey("categories", "png");

        assertThat(first).isNotEqualTo(second).matches("categories/[0-9a-f]{32}\\.png");
        assertThat(ImageKeys.isValid(first)).isTrue();
        assertThat(ImageKeys.isValid("categories/notes.txt")).isFalse();
    }

    private static LocalFolderImageStorage storageIn(Path folder) {
        return new LocalFolderImageStorage(new MediaProperties(folder, 5_242_880, 6000, 1600, null));
    }
}
