package giftshop.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;

/**
 * Session-cookie security for the Angular apps:
 * <ul>
 *   <li>Sign-in at POST /api/v1/auth/login, sign-out at POST /api/v1/auth/logout.</li>
 *   <li>/api/v1/admin/** needs ROLE_ADMIN: 401 when signed out, 403 for other roles.</li>
 *   <li>CSRF: the XSRF-TOKEN cookie is echoed by Angular as the X-XSRF-TOKEN header.</li>
 * </ul>
 */
@Configuration
public class SecurityConfig {

    @Bean
    CsrfTokenRepository csrfTokenRepository() {
        // Readable by JavaScript on purpose: the app copies it into the X-XSRF-TOKEN header.
        return CookieCsrfTokenRepository.withHttpOnlyFalse();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, CsrfTokenRepository csrfTokenRepository) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/v1/auth/me").authenticated()
                .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/**").permitAll()
                .requestMatchers("/error").permitAll()
                .anyRequest().denyAll())
            .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokenRepository))
            .exceptionHandling(errors -> errors
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .logout(logout -> logout
                .logoutUrl("/api/v1/auth/logout")
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
            .httpBasic(basic -> basic.disable())
            .formLogin(form -> form.disable());
        return http.build();
    }
}
