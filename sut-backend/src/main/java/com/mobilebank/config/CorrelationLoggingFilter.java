package com.mobilebank.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
@Order(1)
public class CorrelationLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(CorrelationLoggingFilter.class);
    public static final String CORRELATION_HEADER = "X-Correlation-ID";
    private static final int MAX_CORRELATION_LENGTH = 64;

    private final BugSimulationProperties properties;
    private final ObjectMapper objectMapper;
    private final Object fileLock = new Object();

    public CorrelationLoggingFilter(BugSimulationProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String correlationId = sanitizeCorrelationId(request.getHeader(CORRELATION_HEADER));
        if (correlationId == null) {
            correlationId = "mb-" + UUID.randomUUID();
        }

        MDC.put("correlationId", correlationId);
        response.setHeader(CORRELATION_HEADER, correlationId);
        long startNanos = System.nanoTime();

        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            String errorCode = (String) request.getAttribute("qaErrorCode");
            writeStructuredLog(request, response.getStatus(), durationMs, correlationId, errorCode);
            MDC.clear();
        }
    }

    private void writeStructuredLog(
            HttpServletRequest request,
            int status,
            long durationMs,
            String correlationId,
            String errorCode) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("timestamp", Instant.now().toString());
        entry.put("level", status >= 500 ? "ERROR" : (status >= 400 ? "WARN" : "INFO"));
        entry.put("correlationId", correlationId);
        entry.put("method", request.getMethod());
        entry.put("path", request.getRequestURI());
        entry.put("status", status);
        entry.put("durationMs", durationMs);
        entry.put("errorCode", errorCode == null ? "NONE" : errorCode);
        entry.put("seededBugs", properties.isSeededBugs());

        try {
            String jsonLine = objectMapper.writeValueAsString(entry);
            log.info("API_TRACE {}", jsonLine);
            synchronized (fileLock) {
                Path logPath = Path.of(properties.getLogFile());
                if (logPath.getParent() != null) {
                    Files.createDirectories(logPath.getParent());
                }
                Files.writeString(
                        logPath,
                        jsonLine + System.lineSeparator(),
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND
                );
            }
        } catch (IOException ex) {
            log.warn("Failed to append structured log entry: {}", ex.getMessage());
        }
    }

    private String sanitizeCorrelationId(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String sanitized = raw.replaceAll("[^a-zA-Z0-9._-]", "");
        if (sanitized.isEmpty()) {
            return null;
        }
        return sanitized.length() > MAX_CORRELATION_LENGTH
                ? sanitized.substring(0, MAX_CORRELATION_LENGTH)
                : sanitized;
    }
}
