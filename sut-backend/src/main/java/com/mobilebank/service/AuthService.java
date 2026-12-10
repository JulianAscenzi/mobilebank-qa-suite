package com.mobilebank.service;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.config.JwtService;
import com.mobilebank.model.Dtos.AuthResponse;
import com.mobilebank.model.Dtos.BiometricLoginRequest;
import com.mobilebank.model.Dtos.LoginRequest;
import com.mobilebank.model.Dtos.UserRecord;
import com.mobilebank.repository.BankingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final BankingRepository repository;
    private final JwtService jwtService;
    private final BugSimulationProperties bugProperties;
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(
            BankingRepository repository,
            JwtService jwtService,
            BugSimulationProperties bugProperties) {
        this.repository = repository;
        this.jwtService = jwtService;
        this.bugProperties = bugProperties;
    }

    public AuthResponse loginWithPassword(LoginRequest request) {
        UserRecord user = repository.findUserByUsername(request.username())
                .orElseThrow(() -> new BankingException(HttpStatus.UNAUTHORIZED, "ERR_INVALID_CREDENTIALS", "Invalid username or password"));

        if (user.locked()) {
            throw new BankingException(HttpStatus.LOCKED, "ERR_ACCOUNT_LOCKED", "User account is locked");
        }
        if (!passwordEncoder.matches(request.password(), user.passwordHash())) {
            throw new BankingException(HttpStatus.UNAUTHORIZED, "ERR_INVALID_CREDENTIALS", "Invalid username or password");
        }

        String token = jwtService.generateToken(user.userId(), user.username(), "PASSWORD");
        return new AuthResponse(token, "Bearer", jwtService.getExpirationSeconds(), user.username(), user.fullName(), "PASSWORD");
    }

    public AuthResponse loginWithBiometric(BiometricLoginRequest request) {
        UserRecord user = repository.findUserByUsername(request.username())
                .orElseThrow(() -> new BankingException(HttpStatus.UNAUTHORIZED, "ERR_BIOMETRIC_INVALID", "Biometric verification failed"));

        // BUG-003 (seeded mode): omits locked-account check on biometric authentication path
        if (!bugProperties.isSeededBugs() && user.locked()) {
            throw new BankingException(HttpStatus.LOCKED, "ERR_ACCOUNT_LOCKED", "User account is locked");
        }

        if (!user.biometricToken().equals(request.biometricToken())) {
            throw new BankingException(HttpStatus.UNAUTHORIZED, "ERR_BIOMETRIC_INVALID", "Biometric assertion token mismatch");
        }

        String token = jwtService.generateToken(user.userId(), user.username(), "BIOMETRIC");
        return new AuthResponse(token, "Bearer", jwtService.getExpirationSeconds(), user.username(), user.fullName(), "BIOMETRIC");
    }
}
