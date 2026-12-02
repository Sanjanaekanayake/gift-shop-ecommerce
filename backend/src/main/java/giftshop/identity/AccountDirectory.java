package giftshop.identity;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** For other modules: who is signed in, and the names to show for account ids (e.g. "changed by Amara"). */
@Service
@Transactional(readOnly = true)
public class AccountDirectory {

    private final UserAccountRepository accounts;

    AccountDirectory(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    /**
     * The account behind the current request, or empty for visitors and background work.
     * The session's principal name is the account id (see AuthenticationController).
     */
    public Optional<UUID> signedInAccountId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(authentication.getName()));
        } catch (IllegalArgumentException notAnAccountId) {
            return Optional.empty();
        }
    }

    /** First name (plus last name when known) for each id that still exists. */
    public Map<UUID, String> displayNames(Collection<UUID> ids) {
        return accounts.findAllById(ids).stream().collect(Collectors.toMap(UserAccount::getId, AccountDirectory::displayName));
    }

    private static String displayName(UserAccount account) {
        String lastName = account.getLastName();
        return lastName == null || lastName.isBlank() ? account.getFirstName() : account.getFirstName() + " " + lastName;
    }
}
