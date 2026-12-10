package com.mobilebank.repository;

import com.mobilebank.model.Dtos.AccountSummary;
import com.mobilebank.model.Dtos.BalanceResponse;
import com.mobilebank.model.Dtos.TransferResponse;
import com.mobilebank.model.Dtos.UserRecord;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface BankingRepository {

    Optional<UserRecord> findUserByUsername(String username);

    List<AccountSummary> findAccountsByUserId(int userId);

    Optional<AccountSummary> findAccountByNumber(String accountNumber);

    BalanceResponse getAccountBalance(String accountNumber, int userId);

    TransferResponse executeTransfer(
            String fromAccountNumber,
            String toAccountNumber,
            int userId,
            BigDecimal amount,
            String reference,
            String correlationId,
            boolean bypassDailyLimitCheck,
            String idempotencyKey
    );
}
