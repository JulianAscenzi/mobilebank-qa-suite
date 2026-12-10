package com.mobilebank.controller;

import com.mobilebank.model.Dtos.ApiErrorResponse;
import com.mobilebank.service.BankingException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BankingException.class)
    public ResponseEntity<ApiErrorResponse> handleBankingException(
            BankingException ex,
            HttpServletRequest request) {
        request.setAttribute("qaErrorCode", ex.getErrorCode());
        return ResponseEntity.status(ex.getStatus()).body(new ApiErrorResponse(
                Instant.now().toString(),
                ex.getStatus().value(),
                ex.getErrorCode(),
                ex.getMessage(),
                request.getRequestURI(),
                MDC.get("correlationId")
        ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .collect(Collectors.joining("; "));
        request.setAttribute("qaErrorCode", "ERR_VALIDATION");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiErrorResponse(
                Instant.now().toString(),
                HttpStatus.BAD_REQUEST.value(),
                "ERR_VALIDATION",
                message,
                request.getRequestURI(),
                MDC.get("correlationId")
        ));
    }
}
