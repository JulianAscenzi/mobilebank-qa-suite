package com.mobilebank.integration;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MSSQLServerContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class MobileBankE2EIntegrationIT {

    @Container
    static final MSSQLServerContainer<?> SQL_SERVER =
            new MSSQLServerContainer<>("mcr.microsoft.com/mssql/server:2022-latest")
                    .acceptLicense();

    @BeforeAll
    static void bootstrapSchema() throws Exception {
        DriverManagerDataSource masterDs = new DriverManagerDataSource(
                SQL_SERVER.getJdbcUrl(),
                SQL_SERVER.getUsername(),
                SQL_SERVER.getPassword()
        );
        executeSqlBatches(masterDs, resolveScript("01_schema.sql"));
        executeSqlBatches(masterDs, resolveScript("02_stored_procedures.sql"));
        executeSqlBatches(masterDs, resolveScript("03_seed_data.sql"));
    }

    @DynamicPropertySource
    static void overrideProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> SQL_SERVER.getJdbcUrl() + ";databaseName=MobileBankQA");
        registry.add("spring.datasource.username", SQL_SERVER::getUsername);
        registry.add("spring.datasource.password", SQL_SERVER::getPassword);
        registry.add("mobilebank.qa.log-file", () -> "target/test-logs/e2e-it.log");
    }

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @Order(1)
    @DisplayName("Full Spring Boot E2E: Idempotency-Key prevents duplicate debit on retry")
    void fullStackIdempotentTransfer() {
        String token = login("qa_primary", "QaPass123!");
        BigDecimal initialBalance = fetchBalance(token, "MB-1001-0001");

        HttpHeaders headers = authJsonHeaders(token);
        headers.set("Idempotency-Key", "e2e-idem-key-001");
        Map<String, Object> payload = Map.of(
                "fromAccountNumber", "MB-1001-0001",
                "toAccountNumber", "MB-2001-0001",
                "amount", 50.00,
                "reference", "Idempotent retry check"
        );

        ResponseEntity<Map> first = restTemplate.postForEntity("/api/v1/transfers", new HttpEntity<>(payload, headers), Map.class);
        ResponseEntity<Map> second = restTemplate.postForEntity("/api/v1/transfers", new HttpEntity<>(payload, headers), Map.class);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(first.getBody()).isNotNull();
        assertThat(second.getBody()).isNotNull();
        assertThat(second.getBody().get("transactionId")).isEqualTo(first.getBody().get("transactionId"));

        BigDecimal afterBalance = fetchBalance(token, "MB-1001-0001");
        assertThat(afterBalance).isEqualByComparingTo(initialBalance.subtract(new BigDecimal("50.00")));
    }

    @Test
    @Order(2)
    @DisplayName("Full Spring Boot E2E: BOLA/IDOR blocks cross-user balance inquiry and debit")
    void fullStackBolaHorizontalAuthorizationCheck() {
        String secondaryToken = login("qa_secondary", "QaPass123!");
        HttpHeaders headers = authJsonHeaders(secondaryToken);

        ResponseEntity<Map> balanceResp = restTemplate.exchange(
                "/api/v1/accounts/MB-1001-0001/balance",
                HttpMethod.GET,
                new HttpEntity<>(headers),
                Map.class
        );
        assertThat(balanceResp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(balanceResp.getBody()).containsEntry("errorCode", "ERR_ACCOUNT_NOT_FOUND");

        Map<String, Object> spoofedTransfer = Map.of(
                "fromAccountNumber", "MB-1001-0001",
                "toAccountNumber", "MB-2001-0001",
                "amount", 10.00,
                "reference", "BOLA attempt"
        );
        ResponseEntity<Map> transferResp = restTemplate.postForEntity(
                "/api/v1/transfers",
                new HttpEntity<>(spoofedTransfer, headers),
                Map.class
        );
        assertThat(transferResp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(transferResp.getBody()).containsEntry("errorCode", "ERR_ACCOUNT_NOT_FOUND");
    }

    @Test
    @Order(3)
    @DisplayName("Full Spring Boot E2E: Parallel transfers respect daily limit and SQL integrity")
    void fullStackConcurrentTransfersPreventRaceCondition() throws Exception {
        String token = login("qa_primary", "QaPass123!");
        int threads = 6;
        CountDownLatch startGate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Callable<ResponseEntity<Map>>> tasks = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final int idx = i;
            tasks.add(() -> {
                startGate.await();
                HttpHeaders headers = authJsonHeaders(token);
                headers.set("X-Correlation-ID", "concurrent-cid-" + idx);
                Map<String, Object> body = Map.of(
                        "fromAccountNumber", "MB-1001-0001",
                        "toAccountNumber", "MB-2001-0001",
                        "amount", 500.00,
                        "reference", "Parallel race test #" + idx
                );
                return restTemplate.postForEntity("/api/v1/transfers", new HttpEntity<>(body, headers), Map.class);
            });
        }

        List<Future<ResponseEntity<Map>>> futures = new ArrayList<>();
        for (Callable<ResponseEntity<Map>> task : tasks) {
            futures.add(pool.submit(task));
        }
        startGate.countDown();

        int createdCount = 0;
        int rejectedCount = 0;
        for (Future<ResponseEntity<Map>> future : futures) {
            ResponseEntity<Map> resp = future.get();
            if (resp.getStatusCode() == HttpStatus.CREATED) {
                createdCount++;
            } else {
                rejectedCount++;
            }
        }
        pool.shutdown();

        // Initial daily limit is 2000.00; Order(1) used 50.00, leaving 1950.00 -> at most 3 x 500.00 can succeed
        assertThat(createdCount).isEqualTo(3);
        assertThat(rejectedCount).isEqualTo(3);

        BigDecimal remainingBalance = fetchBalance(token, "MB-1001-0001");
        assertThat(remainingBalance).isEqualByComparingTo("3450.00");

        String integrity = jdbcTemplate.query(
                "EXEC dbo.sp_VerifyTransactionIntegrity",
                rs -> rs.next() ? rs.getString("IntegrityStatus") : "MISSING"
        );
        assertThat(integrity).isEqualTo("PASS");
    }

    private String login(String username, String password) {
        ResponseEntity<Map> resp = restTemplate.postForEntity(
                "/api/v1/auth/login",
                Map.of("username", username, "password", password),
                Map.class
        );
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isNotNull();
        return (String) resp.getBody().get("token");
    }

    private BigDecimal fetchBalance(String token, String accountNumber) {
        ResponseEntity<Map> resp = restTemplate.exchange(
                "/api/v1/accounts/" + accountNumber + "/balance",
                HttpMethod.GET,
                new HttpEntity<>(authJsonHeaders(token)),
                Map.class
        );
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        return new BigDecimal(resp.getBody().get("balance").toString());
    }

    private HttpHeaders authJsonHeaders(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token);
        return headers;
    }

    private static Path resolveScript(String fileName) {
        Path direct = Path.of("..", "db-sqlserver", fileName);
        return Files.exists(direct) ? direct : Path.of("db-sqlserver", fileName);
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
