package com.mobilebank.service;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.model.Dtos.AccountSummary;
import com.mobilebank.model.Dtos.BalanceResponse;
import com.mobilebank.model.Dtos.TransferRequest;
import com.mobilebank.model.Dtos.TransferResponse;
import com.mobilebank.repository.BankingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class TransferService {

    private final BankingRepository repository;
    private final BugSimulationProperties bugProperties;

    public TransferService(BankingRepository repository, BugSimulationProperties bugProperties) {
        this.repository = repository;
        this.bugProperties = bugProperties;
    }

    public List<AccountSummary> listAccounts(int userId) {
        return repository.findAccountsByUserId(userId);
    }

    public BalanceResponse getBalance(String accountNumber, int userId) {
        return repository.getAccountBalance(accountNumber, userId);
    }

    public TransferResponse executeTransfer(TransferRequest request, int userId, String correlationId, String idempotencyKey) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BankingException(HttpStatus.BAD_REQUEST, "ERR_INVALID_AMOUNT", "Transfer amount must be greater than zero");
        }
        if (request.fromAccountNumber().equals(request.toAccountNumber())) {
            throw new BankingException(HttpStatus.BAD_REQUEST, "ERR_SAME_ACCOUNT", "Source and destination accounts must differ");
        }

        // BUG-001 (seeded mode): bypasses daily transfer limit validation inside sp_ExecuteTransfer
        boolean bypassDailyLimit = bugProperties.isSeededBugs();

        return repository.executeTransfer(
                request.fromAccountNumber(),
                request.toAccountNumber(),
                userId,
                request.amount(),
                request.reference(),
                correlationId,
                bypassDailyLimit,
                idempotencyKey
        );
    }
}
