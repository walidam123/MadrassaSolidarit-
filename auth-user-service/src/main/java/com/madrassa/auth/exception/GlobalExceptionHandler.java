package com.madrassa.auth.exception;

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

    private static final Map<String, String> FIELD_LABELS = Map.ofEntries(
            Map.entry("firstName", "Prénom"),
            Map.entry("lastName", "Nom"),
            Map.entry("email", "Adresse e-mail"),
            Map.entry("newEmail", "Nouvelle adresse e-mail"),
            Map.entry("password", "Mot de passe"),
            Map.entry("currentPassword", "Mot de passe actuel"),
            Map.entry("newPassword", "Nouveau mot de passe"),
            Map.entry("phone", "Téléphone"),
            Map.entry("name", "Nom de la structure"),
            Map.entry("type", "Type de structure"),
            Map.entry("region", "Région"),
            Map.entry("city", "Ville"),
            Map.entry("role", "Rôle"),
            Map.entry("reason", "Motif")
    );

    @ExceptionHandler(ApiException.class)
    public ProblemDetail handleApi(ApiException ex) {
        return ProblemDetail.forStatusAndDetail(ex.getStatus(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(f -> {
            String key = f.getField();
            int dot = key.lastIndexOf('.');
            String shortKey = dot >= 0 ? key.substring(dot + 1) : key;
            errors.putIfAbsent(FIELD_LABELS.getOrDefault(shortKey, shortKey), f.getDefaultMessage());
        });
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
                HttpStatus.CONFLICT, "Cette donnée existe déjà ou est encore utilisée par d'autres éléments.");
    }

    @ExceptionHandler({FeignException.class, CallNotPermittedException.class})
    public ProblemDetail handleDownstreamUnavailable(Exception ex) {
        log.warn("Appel inter-services echoue : {}", ex.getMessage());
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
}
