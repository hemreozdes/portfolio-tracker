package com.hemreozdes.portfoliotracker;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.hemreozdes.portfoliotracker.CsrfTestSupport.realCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * S0-1 K2 (security baseline): the chain is tested exactly as Spring REALLY builds it
 * (full application context + real PostgreSQL). Docker must be running.
 * One class on purpose: a different @Import set would start a second context and a second container.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, SecurityIntegrationTest.SecuredTestController.class})
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Protected endpoints that exist only in tests. */
    @RestController
    static class SecuredTestController {

        @GetMapping("/api/test/secured")
        String secured() {
            return "ok";
        }

        @PreAuthorize("denyAll()") // nobody may access: 403 if method security is on, 200 if off
        @GetMapping("/api/test/deny-all")
        String denyAll() {
            return "THIS TEXT MUST NOT BE VISIBLE";
        }

        @PostMapping("/api/test/write")
        String write() {
            return "written";
        }

        @GetMapping("/api/test/session")
        String session(HttpSession session) {
            session.setAttribute("probe", "1"); // forces Spring Session to create and persist a session
            return "session";
        }
    }

    @Test
    @DisplayName("S0-1 K2 (security) K1: unauthenticated request gets 401 ProblemDetail; unknown API path also 401, not 404")
    void S0_1_K2_K1_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/test/secured"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTH_UNAUTHENTICATED"));

        mockMvc.perform(get("/api/no-such-path")) // prevents endpoint discovery
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser
    @DisplayName("S0-1 K2 (security) K1 control: authenticated request reaches the protected endpoint")
    void S0_1_K2_K1control_authenticated_reachesEndpoint() throws Exception {
        // Positive control: the chain is not a broken "deny everything" chain
        mockMvc.perform(get("/api/test/secured"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok"));
    }

    @Test
    @WithMockUser
    @DisplayName("S0-1 K2 (security) K2: method security is on; denied user gets 403 ProblemDetail")
    void S0_1_K2_K2_methodSecurity_isOnAndReturns403() throws Exception {
        // Also end-to-end proof that GlobalExceptionHandler did not swallow the security exception
        mockMvc.perform(get("/api/test/deny-all"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("AUTH_ACCESS_DENIED"));
    }

    @Test
    @DisplayName("S0-1 K2 (security) K3: health endpoint is open and leaks no details")
    void S0_1_K2_K3_health_isOpenAndDetailFree() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist()) // no db/diskSpace list
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    @DisplayName("S0-1 K2 (security) K4: other actuator endpoints are closed to anonymous users")
    void S0_1_K2_K4_otherActuatorEndpoints_areClosed() throws Exception {
        mockMvc.perform(get("/actuator/env"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("S0-1 K2 (security) K5: static UI paths do not require authentication")
    void S0_1_K2_K5_staticPaths_doNotReturn401() throws Exception {
        // No UI yet (S0-4): the file is missing, so 404 now and 200 from S0-4. Either way it must NOT be 401.
        mockMvc.perform(get("/index.html"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isNotEqualTo(401));
    }

    @Test
    @DisplayName("S0-1 K2 (security) K6: no default Spring user exists (no generated password in the log)")
    void S0_1_K2_K6_noDefaultUser() {
        // Had Spring built its in-memory store, a UserDetailsService bean named "user" store would exist
        assertThat(context.getBeanNamesForType(UserDetailsService.class)).isEmpty();
    }

    @Test
    @DisplayName("S0-1 K2 (security) K7: security headers are present on every response")
    void S0_1_K2_K7_securityHeaders_present() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff")) // browser does not sniff content type
                .andExpect(header().string("X-Frame-Options", "DENY"))           // page cannot be framed by other sites
                .andExpect(header().string("Content-Security-Policy",
                        org.hamcrest.Matchers.containsString("default-src 'self'")));
    }

    @Test
    @WithMockUser
    @DisplayName("S0-1 K2 (security) K8: state-changing request without CSRF token gets 403 AUTH_CSRF_INVALID")
    void S0_1_K2_K8_postWithoutCsrf_returns403CsrfInvalid() throws Exception {
        mockMvc.perform(post("/api/test/write"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_CSRF_INVALID")); // distinct from permission denial
    }

    @Test
    @WithMockUser
    @DisplayName("S0-1 K2 (security) K8 control: state-changing request with a valid CSRF pair succeeds")
    void S0_1_K2_K8control_postWithCsrf_succeeds() throws Exception {
        mockMvc.perform(post("/api/test/write").with(realCsrf()))
                .andExpect(status().isOk())
                .andExpect(content().string("written"));
    }

    @Test
    @WithMockUser
    @DisplayName("S0-1 NFR: SESSION cookie in the raw Set-Cookie header is HttpOnly, Secure, SameSite=Lax and stored in PostgreSQL")
    void S0_1_NFR_sessionCookie_hasFlagsAndIsPersisted() throws Exception {
        Integer before = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM spring_session", Integer.class);

        MvcResult result = mockMvc.perform(get("/api/test/session"))
                .andExpect(status().isOk())
                .andReturn();

        // Behaviour proof: check the raw header the browser receives, not the serializer's settings
        List<String> setCookies = result.getResponse().getHeaders("Set-Cookie");
        String sessionCookie = setCookies.stream()
                .filter(h -> h.startsWith("SESSION="))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No SESSION cookie in Set-Cookie headers: " + setCookies));
        assertThat(sessionCookie)
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Lax")
                .contains("Path=/");

        Integer after = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM spring_session", Integer.class);
        assertThat(after).isEqualTo(before + 1); // the session really landed in the Flyway V1 table
    }
}