package com.hemreozdes.portfoliotracker.common.error;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.ServletException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Error-model tests for S0-1 K2. Only the web layer is started (@WebMvcTest).
 * Security filters are off (addFilters = false): until step 5 adds our SecurityConfig, every request
 * would get 401 and the tests would fail for the wrong reason. Behaviour together with security is tested in step 5.
 */
@WebMvcTest(controllers = GlobalExceptionHandlerTest.ErrorTestController.class,
        // Slice tests ignore the main class's exclude: without this, Boot creates the default user
        // and logs a generated password during this test (H-02)
        excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class)
@Import(GlobalExceptionHandlerTest.ErrorTestController.class) // nested classes are excluded from scanning; load explicitly
@AutoConfigureMockMvc(addFilters = false)
@ExtendWith(OutputCaptureExtension.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    // ------------------------------------------------ test-only endpoints

    /** Example of how a module defines its own error codes (e.g. PortfolioErrorCode). */
    enum TestErrorCode implements ErrorCode {
        SAMPLE_CONFLICT(HttpStatus.CONFLICT);

        private final HttpStatus status;

        TestErrorCode(HttpStatus status) {
            this.status = status;
        }

        @Override
        public String code() {
            return name();
        }

        @Override
        public HttpStatus status() {
            return status;
        }
    }

    record SampleRequest(@NotBlank String name) {
    }

    @RestController
    static class ErrorTestController {

        @GetMapping("/test/domain")
        void domain() {
            throw new DomainException(TestErrorCode.SAMPLE_CONFLICT, "Sample conflict.");
        }

        @PostMapping("/test/validation")
        void validation(@Valid @RequestBody SampleRequest request) {
            // does nothing when the body is valid; tests only exercise the invalid case
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new IllegalStateException("SECRET_DB_DETAIL"); // internal detail that must not leak to the client
        }

        @GetMapping("/test/access-denied")
        void accessDenied() {
            throw new AccessDeniedException("no permission");
        }
    }

    // ------------------------------------------------ acceptance criteria

    @Test
    @DisplayName("S0-1 K2: DomainException returns the code's status and code field as problem+json")
    void S0_1_K2_domainException_returnsCodeStatusAndCodeField() throws Exception {
        mockMvc.perform(get("/test/domain"))
                .andExpect(status().isConflict())                                       // status came from the code
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("SAMPLE_CONFLICT"))                // flat field (Jackson 3 check)
                .andExpect(jsonPath("$.detail").value("Sample conflict."))
                .andExpect(jsonPath("$.instance").value("/test/domain"));
    }

    @Test
    @DisplayName("S0-1 K2: validation error returns 400 and a field list")
    void S0_1_K2_validationError_returns400AndFieldList() throws Exception {
        mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                // message text depends on the locale (tr/en); check presence, not text
                .andExpect(jsonPath("$.errors[0].message").isNotEmpty());
    }

    @Test
    @DisplayName("S0-1 K2: broken JSON returns 400 and does not leak the parser's internal message")
    void S0_1_K2_brokenJson_doesNotLeakParserMessage() throws Exception {
        MvcResult result = mockMvc.perform(post("/test/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{broken"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body)
                .doesNotContain("Unexpected character")   // Jackson's internal message
                .doesNotContain("jackson");               // library/package name
    }

    @Test
    @DisplayName("S0-1 K2: unexpected error leaks no internals and is logged with errorId")
    void S0_1_K2_unexpectedError_leaksNothingAndIsLogged(CapturedOutput output) throws Exception {
        MvcResult result = mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.errorId").isNotEmpty())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body)
                .doesNotContain("SECRET_DB_DETAIL")          // internal message did not reach the client
                .doesNotContain("IllegalStateException")     // class name did not leak
                .doesNotContain("at com.hemreozdes");        // stack trace did not leak

        String errorId = JsonPath.read(body, "$.errorId");
        assertThat(output)
                .contains(errorId)                // same id in the log: a support request can be traced
                .contains("SECRET_DB_DETAIL");    // detail exists only on the server side
    }

    @Test
    @DisplayName("S0-1 K2: unknown path returns 404 with a derived code")
    void S0_1_K2_unknownPath_returns404WithDerivedCode() throws Exception {
        mockMvc.perform(get("/no-such-path"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("HTTP_404"))
                .andExpect(jsonPath("$.instance").value("/no-such-path"));
    }

    @Test
    @DisplayName("S0-1 K2: security exception is not swallowed by the error model; Spring Security decides")
    void S0_1_K2_securityException_isRethrownNotSwallowed() {
        // Filters are off, so the exception surfaces up to MockMvc; that proves it was not turned into a 500
        assertThatThrownBy(() -> mockMvc.perform(get("/test/access-denied")))
                .isInstanceOf(ServletException.class)
                .hasRootCauseInstanceOf(AccessDeniedException.class);
    }
}