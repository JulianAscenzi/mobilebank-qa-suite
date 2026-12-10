package com.mobilebank.soap;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.config.JwtService;
import com.mobilebank.model.Dtos.AccountSummary;
import com.mobilebank.repository.BankingRepository;
import com.mobilebank.service.SoapAccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

@WebMvcTest(controllers = AccountSoapController.class)
@Import({SoapAccountService.class, JwtService.class, BugSimulationProperties.class})
class AccountSoapControllerMockMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BankingRepository repository;

    @Test
    @DisplayName("SOAP ValidateAccountRequest returns valid=true and uppercase USD currency")
    void soapValidateAccount_returnsValidXml() throws Exception {
        when(repository.findAccountByNumber("MB-1001-0001")).thenReturn(Optional.of(
                new AccountSummary("MB-1001-0001", "CHECKING", "USD", new BigDecimal("5000.00"), new BigDecimal("2000.00"), "ACTIVE")
        ));

        String requestXml = """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="http://mobilebank.com/ws/accounts">
                   <soapenv:Body>
                      <acc:ValidateAccountRequest>
                         <acc:accountNumber>MB-1001-0001</acc:accountNumber>
                      </acc:ValidateAccountRequest>
                   </soapenv:Body>
                </soapenv:Envelope>
                """;

        mockMvc.perform(post("/ws/accounts")
                        .contentType(MediaType.TEXT_XML)
                        .content(requestXml))
                .andExpect(status().isOk())
                .andExpect(xpath("//*[local-name()='valid']").string("true"))
                .andExpect(xpath("//*[local-name()='currency']").string("USD"));
    }

    @Test
    @DisplayName("SOAP ValidateAccountRequest returns SOAP Fault for nonexistent account")
    void soapValidateAccount_unknownAccount_returnsFault() throws Exception {
        when(repository.findAccountByNumber("MB-9999-9999")).thenReturn(Optional.empty());

        String requestXml = """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="http://mobilebank.com/ws/accounts">
                   <soapenv:Body>
                      <acc:ValidateAccountRequest>
                         <acc:accountNumber>MB-9999-9999</acc:accountNumber>
                      </acc:ValidateAccountRequest>
                   </soapenv:Body>
                </soapenv:Envelope>
                """;

        mockMvc.perform(post("/ws/accounts")
                        .contentType(MediaType.TEXT_XML)
                        .content(requestXml))
                .andExpect(status().isInternalServerError())
                .andExpect(xpath("//*[local-name()='faultcode']").string("soap:Server"));
    }

    @Test
    @DisplayName("SOAP GetClearingStatusRequest returns ACH-INSTANT eligibility")
    void soapClearingStatus_returnsEligibleXml() throws Exception {
        when(repository.findAccountByNumber("MB-2001-0001")).thenReturn(Optional.of(
                new AccountSummary("MB-2001-0001", "CHECKING", "USD", new BigDecimal("1200.00"), new BigDecimal("1500.00"), "ACTIVE")
        ));

        String requestXml = """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="http://mobilebank.com/ws/accounts">
                   <soapenv:Body>
                      <acc:GetClearingStatusRequest>
                         <acc:accountNumber>MB-2001-0001</acc:accountNumber>
                      </acc:GetClearingStatusRequest>
                   </soapenv:Body>
                </soapenv:Envelope>
                """;

        mockMvc.perform(post("/ws/accounts")
                        .contentType(MediaType.TEXT_XML)
                        .content(requestXml))
                .andExpect(status().isOk())
                .andExpect(xpath("//*[local-name()='clearingNetwork']").string("ACH-INSTANT"))
                .andExpect(xpath("//*[local-name()='eligible']").string("true"));
    }

    @Test
    @DisplayName("SOAP endpoint rejects DOCTYPE XXE payloads with soap:Client Fault")
    void soapXxePayload_returnsClientFault() throws Exception {
        String xxeXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="http://mobilebank.com/ws/accounts">
                   <soapenv:Body>
                      <acc:ValidateAccountRequest>
                         <acc:accountNumber>&xxe;</acc:accountNumber>
                      </acc:ValidateAccountRequest>
                   </soapenv:Body>
                </soapenv:Envelope>
                """;

        mockMvc.perform(post("/ws/accounts")
                        .contentType(MediaType.TEXT_XML)
                        .content(xxeXml))
                .andExpect(status().isInternalServerError())
                .andExpect(xpath("//*[local-name()='faultcode']").string("soap:Client"));
    }

    @Test
    @DisplayName("GET /ws/accounts.wsdl serves WSDL contract")
    void getWsdl_returnsXmlDefinition() throws Exception {
        mockMvc.perform(get("/ws/accounts.wsdl"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_XML))
                .andExpect(xpath("//*[local-name()='service']/@name").string("AccountValidationService"));
    }

    @Test
    @DisplayName("SOAP endpoint rejects accountNumber shorter than XSD minLength=3")
    void soapXsdViolation_returnsClientFault() throws Exception {
        String invalidXml = """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="http://mobilebank.com/ws/accounts">
                   <soapenv:Body>
                      <acc:ValidateAccountRequest>
                         <acc:accountNumber>12</acc:accountNumber>
                      </acc:ValidateAccountRequest>
                   </soapenv:Body>
                </soapenv:Envelope>
                """;

        mockMvc.perform(post("/ws/accounts")
                        .contentType(MediaType.TEXT_XML)
                        .content(invalidXml))
                .andExpect(status().isInternalServerError())
                .andExpect(xpath("//*[local-name()='faultcode']").string("soap:Client"));
    }
}
