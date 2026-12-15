package com.hemreozdes.portfoliotracker.common.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes a ProblemDetail response at filter level (before MVC).
 * The ProblemDetail is first flattened into a Map: extra fields such as "code" end up at the top level
 * regardless of Jackson settings, identical to what the MVC layer produces.
 */
@Component
public class ProblemResponseWriter { // public: module security handlers (identity, Sprint 1) write the same format
    private final JsonMapper jsonMapper; // the Jackson 3 instance configured by Spring Boot

    ProblemResponseWriter(JsonMapper jsonMapper) { // R8: constructor injection
        this.jsonMapper = jsonMapper;
    }

    /** Writes status code, content type and body. */
    public void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), toFlatBody(problem));
    }

    /**
     * RFC 9457 fields + extra fields (code etc.) on the same level. LinkedHashMap: stable field order.
     * Null fields are omitted: in Spring 7 "type" defaults to null, and per RFC 9457 a missing "type"
     * means "about:blank". Also consistent with the MVC layer's output.
     */
    private static Map<String, Object> toFlatBody(ProblemDetail problem) {
        Map<String, Object> body = new LinkedHashMap<>();
        putIfPresent(body, "type", problem.getType());
        putIfPresent(body, "title", problem.getTitle());
        body.put("status", problem.getStatus());      // int: never null
        putIfPresent(body, "detail", problem.getDetail());
        putIfPresent(body, "instance", problem.getInstance());
        if (problem.getProperties() != null) {
            body.putAll(problem.getProperties());
        }
        return body;
    }

    /** Adds the value as text if present; skips the field when null (no NullPointerException risk). */
    private static void putIfPresent(Map<String, Object> body, String key, Object value) {
        if (value != null) {
            body.put(key, value.toString());
        }
    }
}