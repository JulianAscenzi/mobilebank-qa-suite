package com.mobilebank.controller;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.config.JwtService;
import com.mobilebank.model.Dtos.UserRecord;
import com.mobilebank.repository.BankingRepository;
import com.mobilebank.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AuthController.class)
@Import({AuthService.class, JwtService.class, BugSimulationProperties.class, GlobalExceptionHandler.class})
class AuthControllerMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BankingRepository repository;

    @Test
    @DisplayName("POST /api/v1/auth/login returns 200 and JWT for valid user")
    void login_returnsJwt() throws Exception {
        when(repository.findUserByUsername("qa_primary")).thenReturn(Optional.of(
                new UserRecord(
                        1,
                        "qa_primary",
                        "$2a$10$seaTyqBS4JO6X1VTsMeaC.kr.QOjyUpN8A7QvmfWCGDVyNsrIKaYy",
                        "bio-token-primary-001",
                        "Julian Ascenzi",
                        false
                )
        ));

        mockMvc.perform(post("/api/v1/auth/login")
                        .header("X-Correlation-ID", "test-cid-auth-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"qa_primary","password":"QaPass123!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", "test-cid-auth-1"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.authMethod").value("PASSWORD"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/biometric returns 423 Locked for locked account")
    void biometricLogin_lockedAccount_returns423() throws Exception {
        when(repository.findUserByUsername("qa_locked")).thenReturn(Optional.of(
                new UserRecord(4, "qa_locked", "QaPass123!", "bio-token-locked-004", "Locked User", true)
        ));

        mockMvc.perform(post("/api/v1/auth/biometric")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"qa_locked","biometricToken":"bio-token-locked-004","deviceId":"ios-sim"}
                                """))
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.errorCode").value("ERR_ACCOUNT_LOCKED"));
    }
}
