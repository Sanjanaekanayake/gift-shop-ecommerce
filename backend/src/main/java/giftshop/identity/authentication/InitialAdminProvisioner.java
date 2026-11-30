package giftshop.identity.authentication;

import giftshop.identity.UserAccount;
import giftshop.identity.UserAccountRepository;
import giftshop.identity.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first admin from environment variables; does nothing once an admin exists. */
@Component
class InitialAdminProvisioner implements ApplicationRunner {

    static final int MINIMUM_PASSWORD_LENGTH = 12;

    private static final Logger log = LoggerFactory.getLogger(InitialAdminProvisioner.class);

    private final UserAccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final InitialAdminProperties initialAdmin;

    InitialAdminProvisioner(UserAccountRepository accounts, PasswordEncoder passwordEncoder,
                            InitialAdminProperties initialAdmin) {
        this.accounts = accounts;
        this.passwordEncoder = passwordEncoder;
        this.initialAdmin = initialAdmin;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (initialAdmin.isConfigured()) {
            requireStrongPassword(initialAdmin.password());
            if (initialAdmin.resetPassword()) {
                resetExistingAdminPassword();
                return;
            }
        }
        if (accounts.existsByRole(UserRole.ADMIN)) {
            return;
        }
        if (!initialAdmin.isConfigured()) {
            log.warn("No admin account exists yet. Set INITIAL_ADMIN_EMAIL and INITIAL_ADMIN_PASSWORD "
                    + "and restart to create one.");
            return;
        }
        String firstName = initialAdmin.firstName() == null || initialAdmin.firstName().isBlank()
                ? "Admin" : initialAdmin.firstName().trim();
        UserAccount admin = accounts.save(UserAccount.newAdmin(
                initialAdmin.email(), passwordEncoder.encode(initialAdmin.password()), firstName));
        log.info("Created initial admin account {}. INITIAL_ADMIN_PASSWORD can now be removed.", admin.getId());
    }

    private void resetExistingAdminPassword() {
        UserAccount admin = accounts.findByEmailIgnoreCase(UserAccount.normaliseEmail(initialAdmin.email()))
                .filter(account -> account.getRole() == UserRole.ADMIN)
                .orElseThrow(() -> new IllegalStateException(
                        "INITIAL_ADMIN_RESET_PASSWORD is set but INITIAL_ADMIN_EMAIL is not an existing admin"));
        admin.changePasswordHash(passwordEncoder.encode(initialAdmin.password()));
        log.warn("Password reset for admin {}. Remove INITIAL_ADMIN_RESET_PASSWORD and INITIAL_ADMIN_PASSWORD now.",
                admin.getId());
    }

    private static void requireStrongPassword(String password) {
        if (password.length() < MINIMUM_PASSWORD_LENGTH) {
            throw new IllegalStateException(
                    "INITIAL_ADMIN_PASSWORD must be at least " + MINIMUM_PASSWORD_LENGTH + " characters");
        }
    }
}
