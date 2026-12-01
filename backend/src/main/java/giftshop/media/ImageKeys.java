package giftshop.media;

import java.util.UUID;
import java.util.regex.Pattern;

/** Random, unguessable storage keys: {@code <folder>/<32 hex characters>.<jpg|png>}. */
final class ImageKeys {

    private static final Pattern KEY = Pattern.compile("[a-z][a-z-]{0,39}/[0-9a-f]{32}\\.(jpg|png)");
    private static final Pattern FOLDER = Pattern.compile("[a-z][a-z-]{0,39}");

    private ImageKeys() {
    }

    static String newKey(String folder, String extension) {
        if (!FOLDER.matcher(folder).matches()) {
            throw new IllegalArgumentException("Not an image folder name: " + folder);
        }
        return folder + "/" + UUID.randomUUID().toString().replace("-", "") + "." + extension;
    }

    static boolean isValid(String key) {
        return key != null && KEY.matcher(key).matches();
    }
}
