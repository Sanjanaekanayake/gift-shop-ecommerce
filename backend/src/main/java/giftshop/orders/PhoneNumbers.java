package giftshop.orders;

import java.util.Optional;

/**
 * Sri Lankan phone numbers in one shape: "077 123 4567", "+94 77 123 4567" and "0094771234567" all
 * become "0771234567". Keeping one shape lets customers find their order by phone however they type it.
 */
final class PhoneNumbers {

    private PhoneNumbers() {
    }

    static Optional<String> normalise(String typed) {
        if (typed == null) {
            return Optional.empty();
        }
        String digits = typed.replaceAll("[\\s\\-().]", "");
        if (digits.startsWith("+94")) {
            digits = "0" + digits.substring(3);
        } else if (digits.startsWith("0094")) {
            digits = "0" + digits.substring(4);
        } else if (digits.startsWith("94") && digits.length() == 11) {
            digits = "0" + digits.substring(2);
        }
        return digits.matches("0\\d{9}") ? Optional.of(digits) : Optional.empty();
    }
}
