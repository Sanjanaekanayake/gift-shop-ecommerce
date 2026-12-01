package giftshop.catalog;

import java.text.Normalizer;
import java.util.Locale;

/** Web-address names such as {@code gift-boxes} in {@code /category/gift-boxes}. */
public final class Slugs {

    /** Lower-case letters and digits in groups joined by single hyphens; empty means "make one from the name". */
    public static final String PATTERN_OR_EMPTY = "^$|^[a-z0-9]+(-[a-z0-9]+)*$";
    public static final String PATTERN_MESSAGE = "Use lower-case letters, numbers and single hyphens, e.g. gift-boxes.";

    private static final int MAX_LENGTH = 100;

    private Slugs() {
    }

    /** "Teddy Bears & Toys" becomes "teddy-bears-and-toys"; accents are dropped ("Crème" becomes "creme"). */
    public static String fromName(String name) {
        String plain = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replace("&", " and ")
                .replaceAll("['’]", "")
                .replaceAll("[^a-z0-9]+", "-");
        if (plain.length() > MAX_LENGTH) {
            plain = plain.substring(0, MAX_LENGTH);
        }
        return trimHyphens(plain);
    }

    /** After the replacements there is at most one hyphen at either end. */
    private static String trimHyphens(String slug) {
        int start = slug.startsWith("-") ? 1 : 0;
        int end = slug.endsWith("-") ? slug.length() - 1 : slug.length();
        return start >= end ? "" : slug.substring(start, end);
    }

    /** The slug the admin typed, or one made from the name when left empty. */
    public static String chooseSlug(String requestedSlug, String name) {
        return requestedSlug == null || requestedSlug.isBlank() ? fromName(name) : requestedSlug.trim();
    }
}
