package giftshop.identity.web;

import giftshop.identity.UserAccount;
import giftshop.identity.UserAccountRepository;
import giftshop.identity.authentication.LoginAttemptLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Session-based sign-in for the admin app. The session lives in PostgreSQL (Spring Session);
 * sign-out is handled by Spring Security at POST /api/v1/auth/logout.
 */
@RestController
@RequestMapping("/api/v1/auth")
class AuthenticationController {

    private static final Logger log = LoggerFactory.getLogger(AuthenticationController.class);

    private final AuthenticationManager authenticationManager;
    private final UserAccountRepository accounts;
    private final LoginAttemptLimiter loginAttemptLimiter;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();
    private final SecurityContextHolderStrategy securityContextHolder = SecurityContextHolder.getContextHolderStrategy();

    AuthenticationController(AuthenticationManager authenticationManager, UserAccountRepository accounts,
                             LoginAttemptLimiter loginAttemptLimiter, CsrfTokenRepository csrfTokenRepository) {
        this.authenticationManager = authenticationManager;
        this.accounts = accounts;
        this.loginAttemptLimiter = loginAttemptLimiter;
        // New session id (prevents session fixation) and a new CSRF token after sign-in.
        this.sessionAuthenticationStrategy = new CompositeSessionAuthenticationStrategy(List.of(
                new ChangeSessionIdAuthenticationStrategy(),
                new CsrfAuthenticationStrategy(csrfTokenRepository)));
    }

    /** Sets the XSRF-TOKEN cookie, which the app must echo as X-XSRF-TOKEN on POST/PUT/DELETE. */
    @GetMapping("/csrf")
    ResponseEntity<Void> csrfToken(CsrfToken csrfToken) {
        csrfToken.getToken(); // loading the deferred token writes the cookie
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login")
    ResponseEntity<?> login(@Valid @RequestBody LoginRequest login, HttpServletRequest request,
                            HttpServletResponse response) {
        String email = UserAccount.normaliseEmail(login.email());
        String attemptKey = LoginAttemptLimiter.keyFor(email, request.getRemoteAddr());

        if (loginAttemptLimiter.isBlocked(attemptKey)) {
            log.warn("Sign-in refused: too many failed attempts from {}", request.getRemoteAddr());
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                    .header(HttpHeaders.RETRY_AFTER, String.valueOf(loginAttemptLimiter.secondsUntilRetry(attemptKey)))
                    .body(ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                            "Too many sign-in attempts. Try again later."));
        }

        Authentication checked;
        try {
            checked = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(email, login.password()));
        } catch (AuthenticationException failure) {
            loginAttemptLimiter.recordFailure(attemptKey);
            log.warn("Sign-in failed from {}: {}", request.getRemoteAddr(), failure.getClass().getSimpleName());
            // Same answer for unknown email, wrong password and disabled account.
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."));
        }
        loginAttemptLimiter.recordSuccess(attemptKey);

        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow();
        // The session stores only the account id (a String), so sessions survive code changes.
        Authentication signedIn = UsernamePasswordAuthenticationToken.authenticated(
                account.getId().toString(), null, checked.getAuthorities());

        sessionAuthenticationStrategy.onAuthentication(signedIn, request, response);
        SecurityContext context = securityContextHolder.createEmptyContext();
        context.setAuthentication(signedIn);
        securityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        writeRotatedCsrfCookie(request);

        log.info("Signed in user {}", account.getId());
        return ResponseEntity.ok(SignedInUserResponse.from(account));
    }

    /** The signed-in user, or 401 when the session is missing, expired or the account was disabled. */
    @GetMapping("/me")
    ResponseEntity<SignedInUserResponse> currentUser(Authentication authentication, HttpServletRequest request) {
        Optional<UserAccount> account = accountId(authentication)
                .flatMap(accounts::findById)
                .filter(UserAccount::isActive);
        if (account.isEmpty()) {
            HttpSession session = request.getSession(false);
            if (session != null) {
                session.invalidate();
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(SignedInUserResponse.from(account.get()));
    }

    private static Optional<UUID> accountId(Authentication authentication) {
        try {
            return Optional.of(UUID.fromString(authentication.getName()));
        } catch (IllegalArgumentException | NullPointerException notAnAccountId) {
            return Optional.empty();
        }
    }

    private static void writeRotatedCsrfCookie(HttpServletRequest request) {
        if (request.getAttribute(CsrfToken.class.getName()) instanceof CsrfToken rotated) {
            rotated.getToken();
        }
    }
}
