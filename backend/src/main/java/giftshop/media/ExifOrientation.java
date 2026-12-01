package giftshop.media;

/**
 * Reads the EXIF orientation (1-8) of a JPEG. Phone cameras store pictures sideways and set this
 * value instead of rotating the pixels; re-encoding drops EXIF, so the rotation is applied first.
 */
final class ExifOrientation {

    static final int UPRIGHT = 1;

    private static final int ORIENTATION_TAG = 0x0112;

    private ExifOrientation() {
    }

    static int of(byte[] jpeg) {
        try {
            return findInSegments(jpeg);
        } catch (IndexOutOfBoundsException truncated) {
            return UPRIGHT;
        }
    }

    private static int findInSegments(byte[] jpeg) {
        int position = 2; // after the start-of-image marker
        while (position + 4 <= jpeg.length) {
            if (unsigned(jpeg[position]) != 0xFF) {
                return UPRIGHT;
            }
            int marker = unsigned(jpeg[position + 1]);
            if (marker == 0xDA || marker == 0xD9) { // image data or end reached: no EXIF before it
                return UPRIGHT;
            }
            int segmentLength = (unsigned(jpeg[position + 2]) << 8) | unsigned(jpeg[position + 3]);
            if (segmentLength < 2) {
                return UPRIGHT;
            }
            int content = position + 4;
            int segmentEnd = Math.min(jpeg.length, position + 2 + segmentLength);
            if (marker == 0xE1 && startsWithExifHeader(jpeg, content)) {
                return orientationInTiff(jpeg, content + 6, segmentEnd);
            }
            position += 2 + segmentLength;
        }
        return UPRIGHT;
    }

    private static boolean startsWithExifHeader(byte[] jpeg, int at) {
        return at + 6 <= jpeg.length
                && jpeg[at] == 'E' && jpeg[at + 1] == 'x' && jpeg[at + 2] == 'i' && jpeg[at + 3] == 'f'
                && jpeg[at + 4] == 0 && jpeg[at + 5] == 0;
    }

    private static int orientationInTiff(byte[] data, int tiffStart, int end) {
        boolean littleEndian = data[tiffStart] == 'I' && data[tiffStart + 1] == 'I';
        boolean bigEndian = data[tiffStart] == 'M' && data[tiffStart + 1] == 'M';
        if (!littleEndian && !bigEndian) {
            return UPRIGHT;
        }
        long firstDirectoryOffset = read32(data, tiffStart + 4, littleEndian);
        if (firstDirectoryOffset < 8 || tiffStart + firstDirectoryOffset + 2 > end) {
            return UPRIGHT;
        }
        int directory = tiffStart + (int) firstDirectoryOffset;
        int entries = read16(data, directory, littleEndian);
        for (int index = 0; index < entries; index++) {
            int entry = directory + 2 + index * 12;
            if (entry + 12 > end) {
                return UPRIGHT;
            }
            if (read16(data, entry, littleEndian) == ORIENTATION_TAG) {
                int value = read16(data, entry + 8, littleEndian);
                return value >= 1 && value <= 8 ? value : UPRIGHT;
            }
        }
        return UPRIGHT;
    }

    private static int read16(byte[] data, int at, boolean littleEndian) {
        return littleEndian
                ? unsigned(data[at]) | unsigned(data[at + 1]) << 8
                : unsigned(data[at]) << 8 | unsigned(data[at + 1]);
    }

    private static long read32(byte[] data, int at, boolean littleEndian) {
        long low = read16(data, littleEndian ? at : at + 2, littleEndian);
        long high = read16(data, littleEndian ? at + 2 : at, littleEndian);
        return high << 16 | low;
    }

    private static int unsigned(byte value) {
        return value & 0xFF;
    }
}
