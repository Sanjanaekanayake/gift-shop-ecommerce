package giftshop.orders;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * The secret part of a customer's order link (/order/AC-10001?t=...). It is derived from the order id
 * with a server secret, so the same link can be rebuilt for emails and repeated checkout answers; the
 * order row stores only a hash of it.
 */
@Component
class TrackingTokens {

    static final int MIN_SECRET_LENGTH = 32;

    private final SecretKeySpec key;

    TrackingTokens(@Value("${giftshop.orders.tracking-secret}") String secret) {
        if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("giftshop.orders.tracking-secret (ORDER_TRACKING_SECRET) must have at least "
                    + MIN_SECRET_LENGTH + " characters");
        }
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    String tokenFor(UUID orderId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            byte[] id = ByteBuffer.allocate(16).putLong(orderId.getMostSignificantBits())
                    .putLong(orderId.getLeastSignificantBits()).array();
            return Base64.getUrlEncoder().withoutPadding().encodeToString(mac.doFinal(id));
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /** Compares in constant time, so the answer time gives nothing away. */
    static boolean matches(String token, String storedHash) {
        if (token == null || token.length() > 100 || storedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(hash(token).getBytes(StandardCharsets.US_ASCII), storedHash.getBytes(StandardCharsets.US_ASCII));
    }
}
