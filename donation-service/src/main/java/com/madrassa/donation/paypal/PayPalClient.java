package com.madrassa.donation.paypal;

import com.fasterxml.jackson.databind.JsonNode;
import com.madrassa.donation.exception.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Client PayPal REST (Orders v2 + verification de webhook). Aucune donnee de carte ne transite ici :
 * le paiement est fait par le bouton PayPal cote navigateur, nous ne faisons que creer/capturer la commande.
 */
@Component
public class PayPalClient {

    private static final Logger log = LoggerFactory.getLogger(PayPalClient.class);

    private final PayPalProperties props;
    private final RestClient rest;

    private String accessToken;
    private Instant tokenExpiry = Instant.EPOCH;

    public PayPalClient(PayPalProperties props) {
        this.props = props;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) Duration.ofSeconds(5).toMillis());
        factory.setReadTimeout((int) Duration.ofSeconds(15).toMillis());
        this.rest = RestClient.builder().baseUrl(props.baseUrl()).requestFactory(factory).build();
    }

    /** POST /v2/checkout/orders (intent CAPTURE). requestId = cle d'idempotence PayPal-Request-Id. */
    public PayPalOrder createOrder(BigDecimal amount, String currency, String requestId) {
        Map<String, Object> body = Map.of(
                "intent", "CAPTURE",
                "purchase_units", List.of(Map.of(
                        "reference_id", requestId,
                        "amount", Map.of("currency_code", currency, "value", amount.toPlainString()))));
        try {
            JsonNode res = rest.post().uri("/v2/checkout/orders")
                    .headers(h -> {
                        h.setBearerAuth(token());
                        h.set("PayPal-Request-Id", requestId);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().body(JsonNode.class);
            return new PayPalOrder(res.path("id").asText(), res.path("status").asText());
        } catch (RestClientException e) {
            log.error("PayPal createOrder a echoue", e);
            throw ApiException.badGateway("PayPal indisponible ou commande refusee");
        }
    }

    /** POST /v2/checkout/orders/{id}/capture : capture exclusivement cote serveur (RG-04). */
    public PayPalCapture captureOrder(String orderId) {
        try {
            JsonNode res = rest.post().uri("/v2/checkout/orders/{id}/capture", orderId)
                    .headers(h -> {
                        h.setBearerAuth(token());
                        h.set("PayPal-Request-Id", "capture-" + orderId);
                    })
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{}")
                    .retrieve().body(JsonNode.class);
            return parseCapture(res);
        } catch (RestClientException e) {
            log.error("PayPal capture a echoue pour la commande {}", orderId, e);
            throw ApiException.badGateway("La capture PayPal a echoue");
        }
    }

    /**
     * POST /v1/notifications/verify-webhook-signature : verifie la signature cryptographique du webhook.
     * Sans webhook-id configure, aucun webhook n'est accepte.
     */
    public boolean verifyWebhookSignature(Map<String, String> headers, JsonNode event) {
        if (props.webhookId() == null || props.webhookId().isBlank()) {
            log.warn("PAYPAL_WEBHOOK_ID non configure : webhook rejete");
            return false;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("auth_algo", headers.get("PAYPAL-AUTH-ALGO"));
        body.put("cert_url", headers.get("PAYPAL-CERT-URL"));
        body.put("transmission_id", headers.get("PAYPAL-TRANSMISSION-ID"));
        body.put("transmission_sig", headers.get("PAYPAL-TRANSMISSION-SIG"));
        body.put("transmission_time", headers.get("PAYPAL-TRANSMISSION-TIME"));
        body.put("webhook_id", props.webhookId());
        body.put("webhook_event", event);
        try {
            JsonNode res = rest.post().uri("/v1/notifications/verify-webhook-signature")
                    .headers(h -> h.setBearerAuth(token()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve().body(JsonNode.class);
            return "SUCCESS".equals(res.path("verification_status").asText());
        } catch (RestClientException e) {
            log.error("Verification de signature webhook impossible", e);
            return false;
        }
    }

    /** Extrait capture id / statut / montant de la reponse de capture (expose pour les tests). */
    public static PayPalCapture parseCapture(JsonNode res) {
        JsonNode capture = res.path("purchase_units").path(0).path("payments").path("captures").path(0);
        BigDecimal amount = capture.path("amount").hasNonNull("value")
                ? new BigDecimal(capture.path("amount").path("value").asText()) : null;
        return new PayPalCapture(res.path("status").asText(), capture.path("id").asText(null),
                capture.path("status").asText(null), amount, capture.path("amount").path("currency_code").asText(null));
    }

    private synchronized String token() {
        if (accessToken != null && Instant.now().isBefore(tokenExpiry)) {
            return accessToken;
        }
        if (!props.isConfigured()) {
            throw ApiException.unavailable("PayPal non configure (PAYPAL_CLIENT_ID / PAYPAL_CLIENT_SECRET)");
        }
        try {
            JsonNode res = rest.post().uri("/v1/oauth2/token")
                    .headers(h -> h.setBasicAuth(props.clientId(), props.clientSecret()))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body("grant_type=client_credentials")
                    .retrieve().body(JsonNode.class);
            accessToken = res.path("access_token").asText();
            tokenExpiry = Instant.now().plusSeconds(Math.max(60, res.path("expires_in").asLong(300) - 60));
            return accessToken;
        } catch (RestClientException e) {
            log.error("Authentification PayPal impossible", e);
            throw ApiException.badGateway("Authentification PayPal impossible");
        }
    }
}