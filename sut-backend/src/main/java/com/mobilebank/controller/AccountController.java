package com.mobilebank.controller;

import com.mobilebank.config.JwtAuthFilter;
import com.mobilebank.model.Dtos.AccountSummary;
import com.mobilebank.model.Dtos.BalanceResponse;
import com.mobilebank.service.TransferService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/accounts")
public class AccountController {

    private final TransferService transferService;

    public AccountController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping
    public ResponseEntity<List<AccountSummary>> listAccounts(HttpServletRequest request) {
        int userId = (Integer) request.getAttribute(JwtAuthFilter.ATTR_USER_ID);
        return ResponseEntity.ok(transferService.listAccounts(userId));
    }

    @GetMapping("/{accountNumber}/balance")
    public ResponseEntity<BalanceResponse> getBalance(
            @PathVariable String accountNumber,
            HttpServletRequest request) {
        int userId = (Integer) request.getAttribute(JwtAuthFilter.ATTR_USER_ID);
        return ResponseEntity.ok(transferService.getBalance(accountNumber, userId));
    }
}
