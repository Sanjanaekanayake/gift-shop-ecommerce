package giftshop.identity.authentication;

import giftshop.identity.AccountStatus;
import giftshop.identity.UserAccount;
import giftshop.identity.UserAccountRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
class AccountUserDetailsService implements UserDetailsService {

    private final UserAccountRepository accounts;

    AccountUserDetailsService(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        UserAccount account = accounts.findByEmailIgnoreCase(UserAccount.normaliseEmail(email))
                .orElseThrow(() -> new UsernameNotFoundException("No account for this email"));
        return User.withUsername(account.getEmail())
                .password(account.getPasswordHash())
                .roles(account.getRole().name())
                .disabled(account.getStatus() == AccountStatus.DISABLED)
                .build();
    }
}
