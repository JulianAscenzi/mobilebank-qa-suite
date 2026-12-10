package com.mobilebank.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public final class Dtos {

    private Dtos() {}

    public record LoginRequest(
            @NotBlank(message = "username is required") String username,
            @NotBlank(message = "password is required") String password
    ) {}

    public record BiometricLoginRequest(
            @NotBlank(message = "username is required") String username,
            @NotBlank(message = "biometricToken is required") String biometricToken,
            @NotBlank(message = "deviceId is required") String deviceId
    ) {}

    public record AuthResponse(
            String token,
            String tokenType,
            long expiresInSeconds,
            String username,
            String fullName,
            String authMethod
    ) {}

    public record UserRecord(
            int userId,
            String username,
            String passwordHash,
            String biometricToken,
            String fullName,
            boolean locked
    ) {}

    public record AccountSummary(
            String accountNumber,
            String accountType,
            String currency,
            BigDecimal balance,
            BigDecimal dailyTransferLimit,
            String status
    ) {}

    public record BalanceResponse(
            String accountNumber,
            String accountType,
            String currency,
            BigDecimal balance,
            BigDecimal dailyTransferLimit,
            BigDecimal usedToday,
            BigDecimal remainingDailyLimit,
            String status
    ) {}

    public record TransferRequest(
            @NotBlank(message = "fromAccountNumber is required") String fromAccountNumber,
            @NotBlank(message = "toAccountNumber is required") String toAccountNumber,
            @NotNull(message = "amount is required")
            @DecimalMin(value = "0.01", message = "amount must be at least 0.01") BigDecimal amount,
            String reference
    ) {}

    public record TransferResponse(
            String transactionId,
            String status,
            String fromAccountNumber,
            String toAccountNumber,
            BigDecimal amount,
            String currency,
            BigDecimal newSourceBalance,
            String correlationId,
            String createdAt
    ) {}

    public record ApiErrorResponse(
            String timestamp,
            int status,
            String errorCode,
            String message,
            String path,
            String correlationId
    ) {}
}
