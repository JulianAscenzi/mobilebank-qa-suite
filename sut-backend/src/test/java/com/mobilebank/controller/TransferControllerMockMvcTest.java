package com.mobilebank.controller;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.config.JwtService;
import com.mobilebank.model.Dtos.TransferResponse;
import com.mobilebank.repository.BankingRepository;
import com.mobilebank.service.BankingException;
import com.mobilebank.service.TransferService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = TransferController.class)
@Import({TransferService.class, JwtService.class, BugSimulationProperties.class, GlobalExceptionHandler.class})
class TransferControllerMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private BankingRepository repository;

    @Test
    @DisplayName("POST /api/v1/transfers without JWT returns 401 Unauthorized")
    void transfer_withoutJwt_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccountNumber":"MB-1001-0001","toAccountNumber":"MB-2001-0001","amount":50.00}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("ERR_MISSING_JWT"));
    }

    @Test
    @DisplayName("POST /api/v1/transfers with valid JWT returns 201 Created")
    void transfer_withValidJwt_returns201() throws Exception {
        String jwt = jwtService.generateToken(1, "qa_primary", "PASSWORD");
        when(repository.executeTransfer(
                eq("MB-1001-0001"),
                eq("MB-2001-0001"),
                eq(1),
                eq(new BigDecimal("50.00")),
                eq("QA Test"),
                eq("cid-transfer-201"),
                anyBoolean(),
                eq("idem-key-201")))
                .thenReturn(new TransferResponse(
                        "tx-999", "COMPLETED", "MB-1001-0001", "MB-2001-0001",
                        new BigDecimal("50.00"), "USD", new BigDecimal("4950.00"), "cid-transfer-201", "2026-12-09T12:00:00Z"
                ));

        mockMvc.perform(post("/api/v1/transfers")
                        .header("Authorization", "Bearer " + jwt)
                        .header("X-Correlation-ID", "cid-transfer-201")
                        .header("Idempotency-Key", "idem-key-201")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccountNumber":"MB-1001-0001","toAccountNumber":"MB-2001-0001","amount":50.00,"reference":"QA Test"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.newSourceBalance").value(4950.00))
                .andExpect(jsonPath("$.correlationId").value("cid-transfer-201"));
    }

    @Test
    @DisplayName("POST /api/v1/transfers returns 422 when insufficient funds")
    void transfer_insufficientFunds_returns422() throws Exception {
        String jwt = jwtService.generateToken(3, "qa_low_balance", "PASSWORD");
        when(repository.executeTransfer(
                eq("MB-3001-0001"),
                eq("MB-2001-0001"),
                eq(3),
                eq(new BigDecimal("900.00")),
                eq("Overdraft"),
                eq("cid-overdraft"),
                anyBoolean(),
                isNull()))
                .thenThrow(new BankingException(HttpStatus.UNPROCESSABLE_ENTITY, "ERR_INSUFFICIENT_FUNDS", "Insufficient funds"));

        mockMvc.perform(post("/api/v1/transfers")
                        .header("Authorization", "Bearer " + jwt)
                        .header("X-Correlation-ID", "cid-overdraft")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromAccountNumber":"MB-3001-0001","toAccountNumber":"MB-2001-0001","amount":900.00,"reference":"Overdraft"}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("ERR_INSUFFICIENT_FUNDS"));
    }
}
