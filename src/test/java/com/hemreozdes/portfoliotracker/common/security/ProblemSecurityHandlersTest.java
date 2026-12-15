package com.hemreozdes.portfoliotracker.common.security;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the 401/403 handlers. No Spring context; real Jackson 3 writes the body.
 * The integration test wiring them into the security chain is SecurityIntegrationTest.
 */
class ProblemSecurityHandlersTest {

    private final ProblemResponseWriter writer = new ProblemResponseWriter(JsonMapper.builder().build());

    @Test
    @DisplayName("S0-1 K2 (security): 401 is a flat-code ProblemDetail and does not leak the exception message")
    void S0_1_K2_unauthenticated_returns401ProblemDetail() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/sample");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new ProblemAuthenticationEntryPoint(writer)
                .commence(request, response, new InsufficientAuthenticationException("SECRET_DETAIL"));

        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) JsonPath.read(body, "$.code")).isEqualTo("AUTH_UNAUTHENTICATED"); // top level
        assertThat((String) JsonPath.read(body, "$.instance")).isEqualTo("/api/sample");
        assertThat(body).doesNotContain("SECRET_DETAIL").doesNotContain("properties");
    }

    @Test
    @DisplayName("S0-1 K2 (security): 403 is a flat-code ProblemDetail and does not leak the exception message")
    void S0_1_K2_accessDenied_returns403ProblemDetail() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("DELETE", "/api/sample/1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new ProblemAccessDeniedHandler(writer)
                .handle(request, response, new AccessDeniedException("SECRET_DETAIL"));

        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat((String) JsonPath.read(body, "$.code")).isEqualTo("AUTH_ACCESS_DENIED");
        assertThat((String) JsonPath.read(body, "$.detail"))
                .isEqualTo("You do not have permission to perform this action.");
        assertThat(body).doesNotContain("SECRET_DETAIL");
    }
}