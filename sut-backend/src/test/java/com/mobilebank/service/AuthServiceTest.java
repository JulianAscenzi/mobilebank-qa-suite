package com.mobilebank.service;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.config.JwtService;
import com.mobilebank.model.Dtos.AuthResponse;
import com.mobilebank.model.Dtos.BiometricLoginRequest;
import com.mobilebank.model.Dtos.LoginRequest;
import com.mobilebank.model.Dtos.UserRecord;
import com.mobilebank.repository.BankingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private BankingRepository repository;

    private JwtService jwtService;
    private BugSimulationProperties bugProperties;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService("MobileBankQaSuiteSuperSecretSigningKey2026ForHs256!", 3600);
        bugProperties = new BugSimulationProperties();
        bugProperties.setSeededBugs(false);
        authService = new AuthService(repository, jwtService, bugProperties);
    }

    private static final String BCRYPT_QA_PASS = new BCryptPasswordEncoder().encode("QaPass123!");

    @Test
    @DisplayName("Password login issues JWT for active user with valid BCrypt password")
    void loginWithPassword_success() {
        UserRecord user = new UserRecord(1, "qa_primary", BCRYPT_QA_PASS, "bio-001", "Julian Ascenzi", false);
        when(repository.findUserByUsername("qa_primary")).thenReturn(Optional.of(user));

        AuthResponse response = authService.loginWithPassword(new LoginRequest("qa_primary", "QaPass123!"));

        assertThat(response.token()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.authMethod()).isEqualTo("PASSWORD");
        assertThat(jwtService.parseToken(response.token()).getSubject()).isEqualTo("qa_primary");
    }

    @Test
    @DisplayName("Biometric login rejects locked account in clean mode")
    void loginWithBiometric_rejectsLockedAccount() {
        UserRecord lockedUser = new UserRecord(4, "qa_locked", "QaPass123!", "bio-token-locked-004", "Locked User", true);
        when(repository.findUserByUsername("qa_locked")).thenReturn(Optional.of(lockedUser));

        assertThatThrownBy(() -> authService.loginWithBiometric(
                new BiometricLoginRequest("qa_locked", "bio-token-locked-004", "iphone-14")))
                .isInstanceOf(BankingException.class)
                .satisfies(ex -> {
                    BankingException be = (BankingException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.LOCKED);
                    assertThat(be.getErrorCode()).isEqualTo("ERR_ACCOUNT_LOCKED");
                });
    }

    @Test
    @DisplayName("Biometric login rejects mismatched assertion token")
    void loginWithBiometric_rejectsInvalidToken() {
        UserRecord user = new UserRecord(1, "qa_primary", "QaPass123!", "bio-token-primary-001", "Julian Ascenzi", false);
        when(repository.findUserByUsername("qa_primary")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.loginWithBiometric(
                new BiometricLoginRequest("qa_primary", "wrong-bio-token", "pixel-7")))
                .isInstanceOf(BankingException.class)
                .satisfies(ex -> assertThat(((BankingException) ex).getErrorCode()).isEqualTo("ERR_BIOMETRIC_INVALID"));
    }

    @Test
    @DisplayName("Seeded bug mode (BUG-003) bypasses locked account guard on biometric login")
    void loginWithBiometric_seededBug003_allowsLockedUser() {
        bugProperties.setSeededBugs(true);
        UserRecord lockedUser = new UserRecord(4, "qa_locked", "QaPass123!", "bio-token-locked-004", "Locked User", true);
        when(repository.findUserByUsername("qa_locked")).thenReturn(Optional.of(lockedUser));

        AuthResponse response = authService.loginWithBiometric(
                new BiometricLoginRequest("qa_locked", "bio-token-locked-004", "iphone-14")
        );

        assertThat(response.username()).isEqualTo("qa_locked");
        assertThat(response.authMethod()).isEqualTo("BIOMETRIC");
    }

    @Test
    @DisplayName("Password login rejects mismatched BCrypt password")
    void loginWithPassword_wrongPassword_throws401() {
        UserRecord user = new UserRecord(1, "qa_primary", BCRYPT_QA_PASS, "bio-001", "Julian Ascenzi", false);
        when(repository.findUserByUsername("qa_primary")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.loginWithPassword(new LoginRequest("qa_primary", "WrongPass!")))
                .isInstanceOf(BankingException.class)
                .satisfies(ex -> assertThat(((BankingException) ex).getErrorCode()).isEqualTo("ERR_INVALID_CREDENTIALS"));
    }
}
