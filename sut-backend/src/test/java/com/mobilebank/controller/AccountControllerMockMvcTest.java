package com.mobilebank.controller;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.config.JwtService;
import com.mobilebank.model.Dtos.AccountSummary;
import com.mobilebank.model.Dtos.BalanceResponse;
import com.mobilebank.repository.BankingRepository;
import com.mobilebank.service.BankingException;
import com.mobilebank.service.TransferService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AccountController.class)
@Import({TransferService.class, JwtService.class, BugSimulationProperties.class, GlobalExceptionHandler.class})
class AccountControllerMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private BankingRepository repository;

    @Test
    @DisplayName("GET /api/v1/accounts returns user accounts with valid JWT")
    void listAccounts_withValidJwt_returnsAccounts() throws Exception {
        String jwt = jwtService.generateToken(1, "qa_primary", "PASSWORD");
        when(repository.findAccountsByUserId(1)).thenReturn(List.of(
                new AccountSummary("MB-1001-0001", "CHECKING", "USD", new BigDecimal("5000.00"), new BigDecimal("2000.00"), "ACTIVE"),
                new AccountSummary("MB-1001-0002", "SAVINGS", "USD", new BigDecimal("10000.00"), new BigDecimal("5000.00"), "ACTIVE")
        ));

        mockMvc.perform(get("/api/v1/accounts")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].accountNumber").value("MB-1001-0001"))
                .andExpect(jsonPath("$[1].accountNumber").value("MB-1001-0002"));
    }

    @Test
    @DisplayName("GET /api/v1/accounts/{accountNumber}/balance returns stored procedure balance")
    void getBalance_withValidJwt_returnsBalance() throws Exception {
        String jwt = jwtService.generateToken(1, "qa_primary", "PASSWORD");
        when(repository.getAccountBalance("MB-1001-0001", 1)).thenReturn(
                new BalanceResponse(
                        "MB-1001-0001", "CHECKING", "USD",
                        new BigDecimal("5000.00"), new BigDecimal("2000.00"),
                        new BigDecimal("0.00"), new BigDecimal("2000.00"), "ACTIVE"
                )
        );

        mockMvc.perform(get("/api/v1/accounts/MB-1001-0001/balance")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("MB-1001-0001"))
                .andExpect(jsonPath("$.balance").value(5000.00))
                .andExpect(jsonPath("$.remainingDailyLimit").value(2000.00));
    }

    @Test
    @DisplayName("GET /api/v1/accounts/{accountNumber}/balance rejects invalid JWT with 401")
    void getBalance_invalidJwt_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/accounts/MB-1001-0001/balance")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_INVALID_JWT"));
    }

    @Test
    @DisplayName("GET /api/v1/accounts/{accountNumber}/balance returns 404 when not owned by user")
    void getBalance_notFound_returns404() throws Exception {
        String jwt = jwtService.generateToken(1, "qa_primary", "PASSWORD");
        when(repository.getAccountBalance("MB-9999-0001", 1))
                .thenThrow(new BankingException(HttpStatus.NOT_FOUND, "ERR_ACCOUNT_NOT_FOUND", "Account not found"));

        mockMvc.perform(get("/api/v1/accounts/MB-9999-0001/balance")
                        .header("Authorization", "Bearer " + jwt))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_NOT_FOUND"));
    }
}
