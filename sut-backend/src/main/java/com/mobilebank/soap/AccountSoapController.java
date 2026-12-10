package com.mobilebank.soap;

import com.mobilebank.service.SoapAccountService;
import com.mobilebank.service.SoapAccountService.SoapResult;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/ws")
public class AccountSoapController {

    private final SoapAccountService soapAccountService;

    public AccountSoapController(SoapAccountService soapAccountService) {
        this.soapAccountService = soapAccountService;
    }

    @GetMapping(value = "/accounts.wsdl", produces = "text/xml;charset=UTF-8")
    public ResponseEntity<String> getWsdl() throws IOException {
        String wsdl = new ClassPathResource("ws/accounts.wsdl").getContentAsString(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/xml;charset=UTF-8"))
                .body(wsdl);
    }

    @PostMapping(
            value = "/accounts",
            consumes = {MediaType.TEXT_XML_VALUE, MediaType.APPLICATION_XML_VALUE},
            produces = "text/xml;charset=UTF-8"
    )
    public ResponseEntity<String> handleSoap(@RequestBody String soapXml, HttpServletRequest request) {
        SoapResult result = soapAccountService.processSoapRequest(soapXml);
        if (result.httpStatus() >= 400) {
            request.setAttribute("qaErrorCode", "ERR_SOAP_FAULT");
        }
        return ResponseEntity.status(result.httpStatus())
                .contentType(MediaType.parseMediaType("text/xml;charset=UTF-8"))
                .body(result.xmlBody());
    }
}
