package com.hemreozdes.portfoliotracker.common.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * The session cookie (SESSION) is defined explicitly here.
 * Why not yaml: in Boot 4.2 the server.servlet.session.cookie.* properties were observed NOT to apply
 * to the Spring Session cookie (properties were read, cookie was written without flags). Spring Session's
 * documented way is a CookieSerializer bean; the flags are visible in code and proven by
 * SecurityIntegrationTest (raw Set-Cookie header).
 * Bean name differs from Boot's: if Boot does not back off, two beans clash and startup fails loudly.
 */
@Configuration(proxyBeanMethods = false)
class SessionCookieConfig {

    @Bean
    CookieSerializer sessionCookieSerializer() {
        DefaultCookieSerializer serializer = new DefaultCookieSerializer();
        serializer.setCookieName("SESSION");
        serializer.setCookiePath("/");
        serializer.setUseHttpOnlyCookie(true); // JS cannot read it: XSS cannot steal the session
        serializer.setUseSecureCookie(true);   // in every environment; browsers treat http://localhost as secure
        serializer.setSameSite("Lax");         // cookie not sent on cross-site POSTs (defence in depth vs CSRF)
        return serializer;
    }
}