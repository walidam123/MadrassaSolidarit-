package com.madrassa.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Filtre global : valide le JWT (signature + expiration) avant de router vers un microservice.
 * - 401 ProblemDetail si le token est absent/invalide sur une route protegee ;
 * - supprime les headers X-User-* fournis par le client (anti-usurpation) puis les reinjecte
 *   depuis les claims valides ; le header Authorization est conserve (re-verifie par chaque service).
 */
@Component
public class JwtAuthenticationGlobalFilter implements GlobalFilter, Ordered {

    static final String H_USER_ID = "X-User-Id";
    static final String H_USER_ROLE = "X-User-Role";
    static final String H_STRUCTURE_STATUS = "X-Structure-Status";

    /** Routes publiques, toutes methodes. */
    private static final List<String> PUBLIC_ANY = List.of(
            "/api/auth/**", "/api/donations/paypal/webhook",
            "/docs/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/webjars/**",
            "/actuator/**");

    /** Routes publiques en lecture seule (visiteurs : CdCF, acteur "Visiteur"). */
    private static final List<String> PUBLIC_GET = List.of(
            "/api/needs/**", "/api/categories/**", "/api/analytics/public/**",
            "/api/structures/**",
            "/api/donations/receipts/verify/**",
            "/api/media/files/**", "/api/media/structures/**",
            "/api/media/needs/**", "/api/media/donations/**");

    private final AntPathMatcher matcher = new AntPathMatcher();
    private final SecretKey key;

    public JwtAuthenticationGlobalFilter(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // Preflight CORS : traite par la configuration globalcors
        if (request.getMethod() == HttpMethod.OPTIONS) {
            return chain.filter(exchange);
        }

        Claims claims = extractClaims(request);
        boolean isPublic = isPublic(request.getMethod(), path);

        if (claims == null && !isPublic) {
            return unauthorized(exchange, "Token JWT manquant, invalide ou expire");
        }

        ServerHttpRequest.Builder builder = request.mutate().headers(h -> {
            h.remove(H_USER_ID);
            h.remove(H_USER_ROLE);
            h.remove(H_STRUCTURE_STATUS);
        });
        if (claims != null) {
            builder.header(H_USER_ID, claims.getSubject());
            builder.header(H_USER_ROLE, String.valueOf(claims.get("role")));
            Object structureStatus = claims.get("structureStatus");
            if (structureStatus != null) {
                builder.header(H_STRUCTURE_STATUS, structureStatus.toString());
            }
        }
        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    private Claims extractClaims(ServerHttpRequest request) {
        String header = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(header.substring(7)).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            return null;
        }
    }

    private boolean isPublic(HttpMethod method, String path) {
        if (PUBLIC_ANY.stream().anyMatch(p -> matcher.match(p, path))) {
            return true;
        }
        return HttpMethod.GET.equals(method) && PUBLIC_GET.stream().anyMatch(p -> matcher.match(p, path));
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String detail) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        String body = "{\"type\":\"about:blank\",\"title\":\"Unauthorized\",\"status\":401,\"detail\":\""
                + detail + "\",\"instance\":\"" + exchange.getRequest().getURI().getPath() + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
