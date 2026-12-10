package com.mobilebank.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mobilebank.model.Dtos.ApiErrorResponse;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;

@Component
@Order(2)
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ATTR_USER_ID = "authUserId";
    public static final String ATTR_USERNAME = "authUsername";

    private final JwtService jwtService;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(JwtService jwtService, ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/v1/accounts") && !path.startsWith("/api/v1/transfers");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            writeUnauthorized(request, response, "ERR_MISSING_JWT", "Missing or malformed Authorization Bearer token");
            return;
        }

        String token = header.substring(7).trim();
        try {
            Claims claims = jwtService.parseToken(token);
            Integer userId = claims.get("userId", Integer.class);
            if (userId == null) {
                writeUnauthorized(request, response, "ERR_INVALID_JWT", "Token missing userId claim");
                return;
            }
            request.setAttribute(ATTR_USER_ID, userId);
            request.setAttribute(ATTR_USERNAME, claims.getSubject());
            filterChain.doFilter(request, response);
        } catch (JwtException | IllegalArgumentException ex) {
            writeUnauthorized(request, response, "ERR_INVALID_JWT", "Invalid or expired JWT token");
        }
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response, String code, String message)
            throws IOException {
        String correlationId = MDC.get("correlationId");
        request.setAttribute("qaErrorCode", code);
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiErrorResponse error = new ApiErrorResponse(
                Instant.now().toString(),
                HttpStatus.UNAUTHORIZED.value(),
                code,
                message,
                request.getRequestURI(),
                correlationId
        );
        objectMapper.writeValue(response.getWriter(), error);
    }
}
