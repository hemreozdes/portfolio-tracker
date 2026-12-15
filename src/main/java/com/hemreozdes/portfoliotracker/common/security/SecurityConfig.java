package com.hemreozdes.portfoliotracker.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.savedrequest.NullRequestCache;

/**
 * Security baseline. Rules are read TOP TO BOTTOM; the first match wins.
 * Principle: everything that carries data (/api) is protected for every HTTP method. Only the static UI
 * requested with GET (files + SPA routes → index.html) is open; rule R9 (ArchUnit, S0-2) forces every
 * data endpoint under /api.
 * Login/logout (formLogin + identity handlers) arrive in Sprint 1; this is the login-less S0 baseline.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

    /**
     * Content Security Policy: the page may load scripts, styles and images only from its own server.
     * Second line of defence against XSS: even an injected script cannot pull code from elsewhere.
     */
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'self'; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'";

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http,
                                            ProblemAuthenticationEntryPoint authenticationEntryPoint,
                                            ProblemAccessDeniedHandler accessDeniedHandler) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/**").authenticated()                       // 1. data: protected for every method
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()  // 2. detail-free health status
                        .requestMatchers("/actuator/**").authenticated()                  // 3. other actuator endpoints closed
                        .requestMatchers("/error").permitAll()                            // 4. don't hide the real error behind 401
                        .requestMatchers(HttpMethod.GET, "/**").permitAll()               // 5. UI: GET only, files/index.html only
                        .anyRequest().authenticated())                                    // 6. everything else (POST /x etc.) closed
                .httpBasic(AbstractHttpConfigurer::disable)  // no browser password pop-up
                // The SPA remembers "return here after login" itself. Letting Spring do it would open a database
                // session on every anonymous request (crawler/DoS cost): disabled.
                .requestCache(cache -> cache.requestCache(new NullRequestCache()))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives(CONTENT_SECURITY_POLICY)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint)  // 401 → ProblemDetail
                        .accessDeniedHandler(accessDeniedHandler))           // 403 → ProblemDetail
                // CSRF (SPA pattern): token in the XSRF-TOKEN cookie, client echoes it in the X-XSRF-TOKEN header.
                // The cookie is readable by JS on purpose: the token is not a credential; SESSION stays HttpOnly.
                .csrf(csrf -> csrf.spa());
        return http.build();
    }
}