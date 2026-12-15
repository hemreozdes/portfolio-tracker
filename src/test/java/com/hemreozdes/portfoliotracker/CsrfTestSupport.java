package com.hemreozdes.portfoliotracker;

import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.Arrays;
import java.util.stream.Stream;

/**
 * CSRF in tests: exactly the real SPA flow (XSRF-TOKEN cookie + X-XSRF-TOKEN header with the same value).
 * Spring Security Test's csrf() helper is deliberately NOT used: it permanently changes the token repository
 * of the shared CsrfFilter and breaks later test classes that reuse the cached context
 * (enforced by rule T1, S0-2).
 */
public final class CsrfTestSupport {

    public static final String TOKEN = "test-csrf-token-1";

    private CsrfTestSupport() {
        // static method only
    }

    /** Adds a valid CSRF pair to the request; existing cookies (e.g. SESSION) are kept. */
    public static RequestPostProcessor realCsrf() {
        return request -> {
            Cookie[] existing = request.getCookies() == null ? new Cookie[0] : request.getCookies();
            request.setCookies(Stream.concat(Arrays.stream(existing), Stream.of(new Cookie("XSRF-TOKEN", TOKEN)))
                    .toArray(Cookie[]::new));
            request.addHeader("X-XSRF-TOKEN", TOKEN);
            return request;
        };
    }
}