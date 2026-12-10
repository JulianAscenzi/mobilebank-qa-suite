package com.mobilebank.controller;

import com.mobilebank.config.CorrelationLoggingFilter;
import com.mobilebank.config.JwtAuthFilter;
import com.mobilebank.model.Dtos.TransferRequest;
import com.mobilebank.model.Dtos.TransferResponse;
import com.mobilebank.service.TransferService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transfers")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping
    public ResponseEntity<TransferResponse> executeTransfer(
            @Valid @RequestBody TransferRequest body,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            HttpServletRequest request,
            HttpServletResponse response) {
        int userId = (Integer) request.getAttribute(JwtAuthFilter.ATTR_USER_ID);
        String correlationId = response.getHeader(CorrelationLoggingFilter.CORRELATION_HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = "mb-local";
        }
        TransferResponse created = transferService.executeTransfer(body, userId, correlationId, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
