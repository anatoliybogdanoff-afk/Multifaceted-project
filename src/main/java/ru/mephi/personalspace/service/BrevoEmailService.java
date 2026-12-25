package ru.mephi.personalspace.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;

@Service
public class BrevoEmailService {
    private static final Logger log = LoggerFactory.getLogger(BrevoEmailService.class);
    private final RestClient client;
    private final String apiKey;
    private final String from;

    public BrevoEmailService(@Value("${app.brevo.api-key:}") String apiKey,
                             @Value("${app.mail.from:}") String from) {
        this.apiKey = apiKey;
        this.from = from;
        var http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder()
                .requestFactory(factory)
                .baseUrl("https://api.brevo.com")
                .build();
    }

    public void send(String recipient, String subject, String text) {
        if (apiKey.isBlank() || from.isBlank() || from.endsWith(".local")) {
            throw new DeliveryException("Set BREVO_API_KEY and verified MAIL_FROM");
        }

        // Spring converts Map and List to JSON using its existing JSON converter.
        var body = Map.of(
                "sender", Map.of("name", "Personal Space", "email", from),
                "to", List.of(Map.of("email", recipient)),
                "subject", subject,
                "textContent", text
        );
        int status;
        try {
            status = client.post()
                    .uri("/v3/smtp/email")
                    .header("api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity()
                    .getStatusCode().value();
        } catch (RestClientResponseException ex) {
            // Do not log the provider response body: it may contain private data.
            throw new DeliveryException("Brevo API returned HTTP " + ex.getStatusCode().value());
        } catch (RestClientException ex) {
            throw new DeliveryException("HTTPS request to Brevo failed: " + ex.getClass().getSimpleName());
        }
        if (status != 201) throw new DeliveryException("Unexpected Brevo HTTP status " + status);
        log.info("Brevo accepted the password reset email (HTTP 201)");
    }

    public static class DeliveryException extends RuntimeException {
        public DeliveryException(String message) {
            super(message);
        }
    }
}
