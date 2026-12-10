package com.mobilebank.repository;

import com.mobilebank.model.Dtos.AccountSummary;
import com.mobilebank.model.Dtos.BalanceResponse;
import com.mobilebank.model.Dtos.TransferResponse;
import com.mobilebank.model.Dtos.UserRecord;
import com.mobilebank.service.BankingException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class SqlServerBankingRepository implements BankingRepository {

    private final JdbcTemplate jdbcTemplate;

    public SqlServerBankingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<UserRecord> findUserByUsername(String username) {
        String sql = "SELECT UserId, Username, PasswordHash, BiometricToken, FullName, IsLocked FROM dbo.Users WHERE Username = ?";
        List<UserRecord> users = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new UserRecord(
                        rs.getInt("UserId"),
                        rs.getString("Username"),
                        rs.getString("PasswordHash"),
                        rs.getString("BiometricToken"),
                        rs.getString("FullName"),
                        rs.getBoolean("IsLocked")
                ),
                username
        );
        return users.stream().findFirst();
    }

    @Override
    public List<AccountSummary> findAccountsByUserId(int userId) {
        String sql = "SELECT AccountNumber, AccountType, Currency, Balance, DailyTransferLimit, Status FROM dbo.Accounts WHERE UserId = ? ORDER BY AccountNumber";
        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AccountSummary(
                        rs.getString("AccountNumber"),
                        rs.getString("AccountType"),
                        rs.getString("Currency"),
                        rs.getBigDecimal("Balance"),
                        rs.getBigDecimal("DailyTransferLimit"),
                        rs.getString("Status")
                ),
                userId
        );
    }

    @Override
    public Optional<AccountSummary> findAccountByNumber(String accountNumber) {
        String sql = "SELECT AccountNumber, AccountType, Currency, Balance, DailyTransferLimit, Status FROM dbo.Accounts WHERE AccountNumber = ?";
        List<AccountSummary> accounts = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new AccountSummary(
                        rs.getString("AccountNumber"),
                        rs.getString("AccountType"),
                        rs.getString("Currency"),
                        rs.getBigDecimal("Balance"),
                        rs.getBigDecimal("DailyTransferLimit"),
                        rs.getString("Status")
                ),
                accountNumber
        );
        return accounts.stream().findFirst();
    }

    @Override
    public BalanceResponse getAccountBalance(String accountNumber, int userId) {
        try {
            return jdbcTemplate.execute((Connection con) -> {
                try (CallableStatement cs = con.prepareCall("{call dbo.sp_GetAccountBalance(?, ?)}")) {
                    cs.setString(1, accountNumber);
                    cs.setInt(2, userId);
                    try (ResultSet rs = cs.executeQuery()) {
                        if (!rs.next()) {
                            throw new BankingException(HttpStatus.NOT_FOUND, "ERR_ACCOUNT_NOT_FOUND", "Account not found");
                        }
                        return new BalanceResponse(
                                rs.getString("AccountNumber"),
                                rs.getString("AccountType"),
                                rs.getString("Currency"),
                                rs.getBigDecimal("Balance"),
                                rs.getBigDecimal("DailyTransferLimit"),
                                rs.getBigDecimal("UsedToday"),
                                rs.getBigDecimal("RemainingDailyLimit"),
                                rs.getString("Status")
                        );
                    }
                }
            });
        } catch (DataAccessException ex) {
            throw translateSqlException(ex);
        }
    }

    @Override
    public TransferResponse executeTransfer(
            String fromAccountNumber,
            String toAccountNumber,
            int userId,
            BigDecimal amount,
            String reference,
            String correlationId,
            boolean bypassDailyLimitCheck,
            String idempotencyKey) {
        try {
            return jdbcTemplate.execute((Connection con) -> {
                try (CallableStatement cs = con.prepareCall("{call dbo.sp_ExecuteTransfer(?, ?, ?, ?, ?, ?, ?, ?)}")) {
                    cs.setString(1, fromAccountNumber);
                    cs.setString(2, toAccountNumber);
                    cs.setInt(3, userId);
                    cs.setBigDecimal(4, amount);
                    cs.setString(5, reference == null ? "" : reference);
                    cs.setString(6, correlationId);
                    cs.setBoolean(7, bypassDailyLimitCheck);
                    cs.setString(8, idempotencyKey);
                    try (ResultSet rs = cs.executeQuery()) {
                        if (!rs.next()) {
                            throw new BankingException(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_TRANSFER_EMPTY", "Transfer returned no receipt");
                        }
                        return new TransferResponse(
                                rs.getString("TransactionId"),
                                rs.getString("Status"),
                                rs.getString("FromAccountNumber"),
                                rs.getString("ToAccountNumber"),
                                rs.getBigDecimal("Amount"),
                                rs.getString("Currency"),
                                rs.getBigDecimal("NewSourceBalance"),
                                rs.getString("CorrelationId"),
                                rs.getTimestamp("CreatedAt").toInstant().toString()
                        );
                    }
                }
            });
        } catch (DataAccessException ex) {
            throw translateSqlException(ex);
        }
    }

    private RuntimeException translateSqlException(DataAccessException ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            if (cursor instanceof SQLException sqlEx) {
                return switch (sqlEx.getErrorCode()) {
                    case 50001 -> new BankingException(HttpStatus.BAD_REQUEST, "ERR_INVALID_AMOUNT", sqlEx.getMessage());
                    case 50002 -> new BankingException(HttpStatus.NOT_FOUND, "ERR_ACCOUNT_NOT_FOUND", sqlEx.getMessage());
                    case 50003 -> new BankingException(HttpStatus.BAD_REQUEST, "ERR_SAME_ACCOUNT", sqlEx.getMessage());
                    case 50004 -> new BankingException(HttpStatus.UNPROCESSABLE_ENTITY, "ERR_INSUFFICIENT_FUNDS", sqlEx.getMessage());
                    case 50005 -> new BankingException(HttpStatus.UNPROCESSABLE_ENTITY, "ERR_DAILY_LIMIT_EXCEEDED", sqlEx.getMessage());
                    case 50006 -> new BankingException(HttpStatus.LOCKED, "ERR_ACCOUNT_INACTIVE", sqlEx.getMessage());
                    case 50007 -> new BankingException(HttpStatus.BAD_REQUEST, "ERR_CURRENCY_MISMATCH", sqlEx.getMessage());
                    default -> new BankingException(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_DATABASE", sqlEx.getMessage());
                };
            }
            cursor = cursor.getCause();
        }
        return new BankingException(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_DATABASE", ex.getMessage());
    }
}
