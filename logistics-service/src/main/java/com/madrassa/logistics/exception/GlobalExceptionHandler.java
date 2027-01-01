package com.madrassa.logistics.exception;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Traduit toutes les exceptions en reponses ProblemDetail (RFC 7807) lisibles pour l'utilisateur. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Map<String, String> FIELD_LABELS = Map.ofEntries(
            Map.entry("title", "Intitulé de la collecte"),
            Map.entry("scheduledDate", "Date planifiée"),
            Map.entry("pickupZone", "Zone de collecte"),
            Map.entry("donationIds", "Dons sélectionnés"),
            Map.entry("donationId", "Don source"),
            Map.entry("beneficiaryStructureId", "Structure bénéficiaire"),
            Map.entry("allocatedQuantity", "Quantité allouée"),
            Map.entry("receivedQuantity", "Quantité reçue")
    );

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handleApi(ApiException ex) {
        return ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(f ->
                errors.putIfAbsent(FIELD_LABELS.getOrDefault(f.getField(), f.getField()), f.getDefaultMessage()));
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Veuillez vérifier les informations saisies.");
        pd.setProperty("errors", errors);
        return pd;
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ProblemDetail handleBadRequest(Exception ex) {
        log.debug("Requete mal formee : {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Certaines informations envoyées sont invalides ou incomplètes.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN, "Vous n'avez pas les droits nécessaires pour effectuer cette action.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Contrainte d'integrite violee : {}", ex.getMostSpecificCause().getMessage());
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT, "Cette donnée existe déjà ou est encore utilisée ailleurs.");
    }

    @ExceptionHandler(FeignException.class)
    public ProblemDetail handleFeign(FeignException ex) {
        int status = ex.status();
        if (status >= 400 && status < 500) {
            String detail = extractProblemDetail(ex.contentUTF8());
            if (detail != null) {
                HttpStatus resolved = HttpStatus.resolve(status);
                return ProblemDetail.forStatusAndDetail(resolved != null ? resolved : HttpStatus.BAD_REQUEST, detail);
            }
        }
        log.warn("Appel inter-services echoue (statut {}) : {}", status, ex.getMessage());
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Cette opération est momentanément indisponible. Veuillez réessayer dans quelques instants.");
    }

    @ExceptionHandler(CallNotPermittedException.class)
    public ProblemDetail handleCircuitOpen(CallNotPermittedException ex) {
        log.warn("Circuit breaker ouvert : {}", ex.getMessage());
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "Cette opération est momentanément indisponible. Veuillez réessayer dans quelques instants.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ProblemDetail handleNotFound(NoResourceFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "La ressource demandée est introuvable.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        String ref = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        log.error("Erreur inattendue [ref={}]", ref, ex);
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Une erreur inattendue est survenue. Veuillez réessayer dans quelques instants.");
        pd.setProperty("reference", ref);
        return pd;
    }

    private static String extractProblemDetail(String body) {
        if (body == null || body.isBlank()) return null;
        try {
            JsonNode node = MAPPER.readTree(body);
            String detail = node.path("detail").asText(null);
            return (detail != null && !detail.isBlank()) ? detail : null;
        } catch (Exception ignored) {
            return null;
        }
    }
}
