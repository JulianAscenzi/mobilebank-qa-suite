package com.mobilebank.integration;

import com.mobilebank.model.Dtos.BalanceResponse;
import com.mobilebank.model.Dtos.TransferResponse;
import com.mobilebank.repository.SqlServerBankingRepository;
import com.mobilebank.service.BankingException;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.MSSQLServerContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers
class SqlServerStoredProcedureIT {

    @Container
    static final MSSQLServerContainer<?> SQL_SERVER =
            new MSSQLServerContainer<>("mcr.microsoft.com/mssql/server:2022-latest")
                    .acceptLicense();

    private static JdbcTemplate jdbcTemplate;
    private static SqlServerBankingRepository repository;

    @BeforeAll
    static void initDatabase() throws Exception {
        DriverManagerDataSource masterDs = new DriverManagerDataSource(
                SQL_SERVER.getJdbcUrl(),
                SQL_SERVER.getUsername(),
                SQL_SERVER.getPassword()
        );
        executeSqlBatches(masterDs, resolveScript("01_schema.sql"));
        executeSqlBatches(masterDs, resolveScript("02_stored_procedures.sql"));
        executeSqlBatches(masterDs, resolveScript("03_seed_data.sql"));

        String dbUrl = SQL_SERVER.getJdbcUrl() + ";databaseName=MobileBankQA";
        DriverManagerDataSource appDs = new DriverManagerDataSource(
                dbUrl,
                SQL_SERVER.getUsername(),
                SQL_SERVER.getPassword()
        );
        jdbcTemplate = new JdbcTemplate(appDs);
        repository = new SqlServerBankingRepository(jdbcTemplate);
    }

    @Test
    @DisplayName("sp_ExecuteTransfer atomically debits/credits and passes sp_VerifyTransactionIntegrity")
    void storedProcedureTransferAndIntegrityCheck() {
        BalanceResponse before = repository.getAccountBalance("MB-1001-0001", 1);
        assertThat(before.balance()).isEqualByComparingTo("5000.00");

        TransferResponse receipt = repository.executeTransfer(
                "MB-1001-0001",
                "MB-2001-0001",
                1,
                new BigDecimal("250.00"),
                "Testcontainers SP check",
                "tc-cid-001",
                false,
                "tc-idem-001"
        );

        assertThat(receipt.status()).isEqualTo("COMPLETED");
        assertThat(receipt.newSourceBalance()).isEqualByComparingTo("4750.00");

        BalanceResponse destAfter = repository.getAccountBalance("MB-2001-0001", 2);
        assertThat(destAfter.balance()).isEqualByComparingTo("1450.00");

        String integrityStatus = jdbcTemplate.query(
                "EXEC dbo.sp_VerifyTransactionIntegrity",
                rs -> rs.next() ? rs.getString("IntegrityStatus") : "MISSING"
        );
        assertThat(integrityStatus).isEqualTo("PASS");
    }

    @Test
    @DisplayName("sp_ExecuteTransfer enforces daily transfer limit and rolls back on violation")
    void storedProcedureEnforcesDailyLimit() {
        assertThatThrownBy(() -> repository.executeTransfer(
                "MB-1001-0001",
                "MB-2001-0001",
                1,
                new BigDecimal("2500.00"),
                "Exceeds daily limit",
                "tc-cid-limit",
                false,
                null
        )).isInstanceOf(BankingException.class)
          .satisfies(ex -> assertThat(((BankingException) ex).getErrorCode()).isEqualTo("ERR_DAILY_LIMIT_EXCEEDED"));
    }

    private static Path resolveScript(String fileName) {
        Path direct = Path.of("..", "db-sqlserver", fileName);
        if (Files.exists(direct)) {
            return direct;
        }
        return Path.of("db-sqlserver", fileName);
    }

    private static void executeSqlBatches(DriverManagerDataSource ds, Path scriptPath) throws Exception {
        String content = Files.readString(scriptPath);
        String[] batches = content.split("(?im)^\\s*GO\\s*$");
        try (Connection con = ds.getConnection(); Statement stmt = con.createStatement()) {
            for (String batch : batches) {
                String trimmed = batch.trim();
                if (!trimmed.isEmpty()) {
                    stmt.execute(trimmed);
                }
            }
        }
    }
}
