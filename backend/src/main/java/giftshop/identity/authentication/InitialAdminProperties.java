package giftshop.identity.authentication;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * First admin account, created once at startup when no admin exists.
 * Set through environment variables (see application.yml), never committed.
 *
 * @param resetPassword when true and the email belongs to an existing admin, replaces
 *                      that admin's password (lock-out recovery). Remove after use.
 */
@ConfigurationProperties("giftshop.initial-admin")
record InitialAdminProperties(String email, String password, String firstName, boolean resetPassword) {

    boolean isConfigured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }
}
