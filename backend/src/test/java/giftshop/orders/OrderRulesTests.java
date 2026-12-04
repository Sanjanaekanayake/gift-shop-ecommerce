package giftshop.orders;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Phone numbers and order links, without a database. */
class OrderRulesTests {

    @Test
    void phoneNumbersAreKeptInOneShape() {
        assertThat(PhoneNumbers.normalise("077 123 4567")).contains("0771234567");
        assertThat(PhoneNumbers.normalise("+94 77 123 4567")).contains("0771234567");
        assertThat(PhoneNumbers.normalise("0094-77-123-4567")).contains("0771234567");
        assertThat(PhoneNumbers.normalise("94771234567")).contains("0771234567");
        assertThat(PhoneNumbers.normalise("(011) 234 5678")).contains("0112345678");
    }

    @Test
    void otherTextIsNotAPhoneNumber() {
        assertThat(PhoneNumbers.normalise("12345")).isEmpty();
        assertThat(PhoneNumbers.normalise("077 123 456")).isEmpty();
        assertThat(PhoneNumbers.normalise("call me")).isEmpty();
        assertThat(PhoneNumbers.normalise(null)).isEmpty();
    }

    @Test
    void orderLinksAreStableSecretAndCheckedByHash() {
        TrackingTokens tokens = new TrackingTokens("a-test-secret-that-is-long-enough-123456");
        UUID orderId = UUID.randomUUID();

        String token = tokens.tokenFor(orderId);
        assertThat(token).hasSize(43).isEqualTo(tokens.tokenFor(orderId));
        assertThat(tokens.tokenFor(UUID.randomUUID())).isNotEqualTo(token);
        assertThat(new TrackingTokens("another-secret-that-is-long-enough-12345").tokenFor(orderId)).isNotEqualTo(token);

        String storedHash = TrackingTokens.hash(token);
        assertThat(storedHash).doesNotContain(token);
        assertThat(TrackingTokens.matches(token, storedHash)).isTrue();
        assertThat(TrackingTokens.matches(token + "x", storedHash)).isFalse();
        assertThat(TrackingTokens.matches(null, storedHash)).isFalse();
    }

    @Test
    void aShortSecretIsRefusedAtStartUp() {
        assertThatThrownBy(() -> new TrackingTokens("too-short")).isInstanceOf(IllegalStateException.class);
    }
}
