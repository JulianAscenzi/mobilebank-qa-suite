package com.mobilebank.service;

import com.mobilebank.config.BugSimulationProperties;
import com.mobilebank.model.Dtos.AccountSummary;
import com.mobilebank.repository.BankingRepository;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.InputStream;
import java.io.StringReader;
import java.util.Optional;

@Service
public class SoapAccountService {

    public static final String TARGET_NS = "http://mobilebank.com/ws/accounts";

    private final BankingRepository repository;
    private final BugSimulationProperties bugProperties;
    private final Schema accountSchema;

    public SoapAccountService(BankingRepository repository, BugSimulationProperties bugProperties) {
        this.repository = repository;
        this.bugProperties = bugProperties;
        this.accountSchema = loadSchema();
    }

    private Schema loadSchema() {
        try (InputStream is = new ClassPathResource("ws/accounts.xsd").getInputStream()) {
            SchemaFactory schemaFactory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            schemaFactory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            return schemaFactory.newSchema(new javax.xml.transform.stream.StreamSource(is));
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load ws/accounts.xsd", ex);
        }
    }

    public SoapResult processSoapRequest(String rawXml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setNamespaceAware(true);

            Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(rawXml)));
            Element bodyElement = findSoapBodyPayload(doc);
            if (bodyElement == null) {
                return new SoapResult(500, buildSoapFault("soap:Client", "Missing SOAP Body operation element"));
            }
            accountSchema.newValidator().validate(new DOMSource(bodyElement));

            String accountNumber = extractTagText(doc, "accountNumber");
            if (accountNumber == null || accountNumber.isBlank()) {
                return new SoapResult(500, buildSoapFault("soap:Client", "Missing required <accountNumber> element"));
            }

            boolean isClearing = doc.getElementsByTagNameNS("*", "GetClearingStatusRequest").getLength() > 0;
            Optional<AccountSummary> accountOpt = repository.findAccountByNumber(accountNumber.trim());
            if (accountOpt.isEmpty()) {
                return new SoapResult(500, buildSoapFault("soap:Server", "Account not found: " + accountNumber.trim()));
            }

            AccountSummary account = accountOpt.get();
            // BUG-002 (seeded mode): violates ISO-4217 uppercase currency contract ([A-Z]{3})
            String currency = bugProperties.isSeededBugs()
                    ? account.currency().toLowerCase()
                    : account.currency().toUpperCase();

            if (isClearing) {
                String xml = """
                        <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="%s">
                           <soapenv:Header/>
                           <soapenv:Body>
                              <acc:GetClearingStatusResponse>
                                 <acc:accountNumber>%s</acc:accountNumber>
                                 <acc:clearingNetwork>ACH-INSTANT</acc:clearingNetwork>
                                 <acc:eligible>%s</acc:eligible>
                                 <acc:currency>%s</acc:currency>
                              </acc:GetClearingStatusResponse>
                           </soapenv:Body>
                        </soapenv:Envelope>
                        """.formatted(
                        TARGET_NS,
                        escapeXml(account.accountNumber()),
                        "ACTIVE".equals(account.status()),
                        escapeXml(currency)
                );
                return new SoapResult(200, xml);
            }

            String xml = """
                    <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:acc="%s">
                       <soapenv:Header/>
                       <soapenv:Body>
                          <acc:ValidateAccountResponse>
                             <acc:accountNumber>%s</acc:accountNumber>
                             <acc:valid>%s</acc:valid>
                             <acc:status>%s</acc:status>
                             <acc:currency>%s</acc:currency>
                          </acc:ValidateAccountResponse>
                       </soapenv:Body>
                    </soapenv:Envelope>
                    """.formatted(
                    TARGET_NS,
                    escapeXml(account.accountNumber()),
                    "ACTIVE".equals(account.status()),
                    escapeXml(account.status()),
                    escapeXml(currency)
            );
            return new SoapResult(200, xml);
        } catch (Exception ex) {
            return new SoapResult(500, buildSoapFault("soap:Client", "Malformed SOAP XML payload: " + ex.getMessage()));
        }
    }

    private Element findSoapBodyPayload(Document doc) {
        NodeList bodies = doc.getElementsByTagNameNS("http://schemas.xmlsoap.org/soap/envelope/", "Body");
        if (bodies.getLength() == 0) {
            return null;
        }
        NodeList children = bodies.item(0).getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                return (Element) node;
            }
        }
        return null;
    }

    private String extractTagText(Document doc, String localName) {
        NodeList nodes = doc.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() == 0) {
            nodes = doc.getElementsByTagName(localName);
        }
        if (nodes.getLength() == 0) {
            return null;
        }
        return nodes.item(0).getTextContent();
    }

    private String buildSoapFault(String faultCode, String faultString) {
        return """
                <soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/">
                   <soapenv:Body>
                      <soapenv:Fault>
                         <faultcode>%s</faultcode>
                         <faultstring>%s</faultstring>
                      </soapenv:Fault>
                   </soapenv:Body>
                </soapenv:Envelope>
                """.formatted(escapeXml(faultCode), escapeXml(faultString));
    }

    private String escapeXml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    public record SoapResult(int httpStatus, String xmlBody) {}
}
