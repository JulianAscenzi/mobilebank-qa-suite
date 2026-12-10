package com.mobilebank.service;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.model.Dtos.TransferRequest;
import com.mobilebank.model.Dtos.TransferResponse;
import com.mobilebank.repository.BankingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private BankingRepository repository;

    private BugSimulationProperties bugProperties;
    private TransferService transferService;

    @BeforeEach
    void setUp() {
        bugProperties = new BugSimulationProperties();
        bugProperties.setSeededBugs(false);
        transferService = new TransferService(repository, bugProperties);
    }

    @Test
    @DisplayName("Executes valid transfer without bypassing daily limit in clean mode")
    void executeTransfer_success() {
        TransferRequest req = new TransferRequest("MB-1001-0001", "MB-2001-0001", new BigDecimal("150.00"), "Rent");
        TransferResponse expected = new TransferResponse(
                "tx-123", "COMPLETED", "MB-1001-0001", "MB-2001-0001",
                new BigDecimal("150.00"), "USD", new BigDecimal("4850.00"), "cid-1", "2026-12-09T12:00:00Z");

        when(repository.executeTransfer("MB-1001-0001", "MB-2001-0001", 1, new BigDecimal("150.00"), "Rent", "cid-1", false, "idem-1"))
                .thenReturn(expected);

        TransferResponse actual = transferService.executeTransfer(req, 1, "cid-1", "idem-1");

        assertThat(actual.status()).isEqualTo("COMPLETED");
        assertThat(actual.newSourceBalance()).isEqualByComparingTo("4850.00");
        verify(repository).executeTransfer("MB-1001-0001", "MB-2001-0001", 1, new BigDecimal("150.00"), "Rent", "cid-1", false, "idem-1");
    }

    @Test
    @DisplayName("Rejects zero amount transfer before hitting database")
    void executeTransfer_rejectsZeroAmount() {
        TransferRequest req = new TransferRequest("MB-1001-0001", "MB-2001-0001", BigDecimal.ZERO, "Zero boundary");

        assertThatThrownBy(() -> transferService.executeTransfer(req, 1, "cid-2", null))
                .isInstanceOf(BankingException.class)
                .satisfies(ex -> {
                    BankingException be = (BankingException) ex;
                    assertThat(be.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(be.getErrorCode()).isEqualTo("ERR_INVALID_AMOUNT");
                });
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("Rejects transfer when source and destination accounts are identical")
    void executeTransfer_rejectsSameAccount() {
        TransferRequest req = new TransferRequest("MB-1001-0001", "MB-1001-0001", new BigDecimal("10.00"), "Self");

        assertThatThrownBy(() -> transferService.executeTransfer(req, 1, "cid-3", null))
                .isInstanceOf(BankingException.class)
                .satisfies(ex -> assertThat(((BankingException) ex).getErrorCode()).isEqualTo("ERR_SAME_ACCOUNT"));
        verifyNoInteractions(repository);
    }

    @Test
    @DisplayName("Seeded bug mode (BUG-001) passes bypassDailyLimitCheck=true to stored procedure")
    void executeTransfer_seededBug001_bypassesDailyLimit() {
        bugProperties.setSeededBugs(true);
        TransferRequest req = new TransferRequest("MB-1001-0001", "MB-2001-0001", new BigDecimal("2500.00"), "Seeded bug");
        TransferResponse expected = new TransferResponse(
                "tx-bug", "COMPLETED", "MB-1001-0001", "MB-2001-0001",
                new BigDecimal("2500.00"), "USD", new BigDecimal("2500.00"), "cid-bug", "2026-12-09T12:00:00Z"
        );
        when(repository.executeTransfer("MB-1001-0001", "MB-2001-0001", 1, new BigDecimal("2500.00"), "Seeded bug", "cid-bug", true, null))
                .thenReturn(expected);

        TransferResponse actual = transferService.executeTransfer(req, 1, "cid-bug", null);

        assertThat(actual.status()).isEqualTo("COMPLETED");
        verify(repository).executeTransfer("MB-1001-0001", "MB-2001-0001", 1, new BigDecimal("2500.00"), "Seeded bug", "cid-bug", true, null);
    }
}
