package com.java.planta_criteria.auth;

import java.util.Map;
import java.util.Set;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import com.java.planta_criteria.critere.CritereNotFoundException;
import com.java.planta_criteria.image.ImageNotFoundException;
import com.java.planta_criteria.observation.ObservationNotFoundException;
import com.java.planta_criteria.observation_critere.ObservationCritereNotFoundException;
import com.java.planta_criteria.serie.SerieNotFoundException;
import com.java.planta_criteria.source.SourceNotFoundException;
import com.java.planta_criteria.statut.StatutNotFoundException;
import com.java.planta_criteria.taxref.TaxrefNotFoundException;
import com.java.planta_criteria.user.UserNotFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Map<Integer, Set<String>> SAFE_MESSAGES =
        Map.of(

            400, Set.of(
                "Le fichier est vide.",
                "Les dimensions de l'image sont trop importantes.",
                "Lien de réinitialisation invalide ou expiré.",
                "Le critère ne correspond pas à la plante observée.",
                "Les identifiants du critère ne correspondent pas.",
                "Le slug fourni est incorrect.",
                "La plante associée au critère ne peut pas être modifiée.",
                "Les identifiants de la source ne correspondent pas.",
                "Le slug fourni ne correspond pas au titre de la source.",
                "Lien de confirmation invalide ou expiré."
            ),

            404, Set.of(
                "Critère d'observation introuvable.",
                "Critère introuvable.",
                "Image introuvable.",
                "Utilisateur introuvable."
            ),

            409, Set.of(
                "Cette plante est déjà présente dans cette collection.",
                "Ce critère est déjà présent dans cette observation.",
                "Cette source bibliographique existe déjà."
            ),

            413, Set.of(
                "Le fichier est trop volumineux."
            ),

            415, Set.of(
                "Le format de l'image est invalide ou non autorisé."
            ),

            503, Set.of(
                "Service temporairement indisponible."
            )
        );
    
    
    @ExceptionHandler(EmailAlreadyUsedException.class)
    public ResponseEntity<Map<String, Object>> handleEmailExists(
        EmailAlreadyUsedException exception
    ) {

        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .cacheControl(CacheControl.noStore())
            .body(Map.of(
                "status", 409,
                "message",
                "Cette adresse email est déjà utilisée."
            ));
    }

    @ExceptionHandler(UsernameAlreadyUsedException.class)
    public ResponseEntity<Map<String, Object>> handleUsernameExists(
        UsernameAlreadyUsedException exception
    ) {

        return ResponseEntity
            .status(HttpStatus.CONFLICT)
            .cacheControl(CacheControl.noStore())
            .body(Map.of(
                "status", 409,
                "message",
                "Ce nom d'utilisateur est déjà utilisé."
            ));
    }

    private ResponseEntity<Map<String, Object>> error(
        HttpStatus status,
        String message
    ) {

        return ResponseEntity
            .status(status)
            .cacheControl(CacheControl.noStore())
            .body(Map.of(
                "status", status.value(),
                "message", message
            ));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>>
        handleValidationError(
            MethodArgumentNotValidException exception
        ) {

        return error(
            HttpStatus.BAD_REQUEST,
            "Les données transmises sont invalides."
        );
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>>
        handleInvalidJson(
            HttpMessageNotReadableException exception
        ) {

        return error(
            HttpStatus.BAD_REQUEST,
            "Le contenu de la requête est invalide."
        );
    }

    @ExceptionHandler({
        TaxrefNotFoundException.class,
        ImageNotFoundException.class,
        ObservationNotFoundException.class,
        SerieNotFoundException.class,
        ObservationCritereNotFoundException.class,
        StatutNotFoundException.class,
        CritereNotFoundException.class,
        SourceNotFoundException.class,
        UserNotFoundException.class
    })
    public ResponseEntity<Map<String, Object>>
        handleResourceNotFound() {

        return error(
            HttpStatus.NOT_FOUND,
            "La ressource demandée est introuvable."
        );
    }

    private String defaultMessage(int status) {

        return switch (status) {

            case 400 ->
                "Les données transmises sont invalides.";

            case 401 ->
                "Authentification requise ou session invalide.";

            case 403 ->
                "Accès non autorisé.";

            case 404 ->
                "La ressource demandée est introuvable.";

            case 405 ->
                "Méthode HTTP non autorisée.";

            case 409 ->
                "La requête est en conflit avec les données existantes.";

            case 413 ->
                "Le contenu transmis est trop volumineux.";

            case 415 ->
                "Le format transmis n'est pas autorisé.";

            case 429 ->
                "Trop de requêtes. Veuillez réessayer ultérieurement.";

            case 503 ->
                "Service temporairement indisponible.";

            default ->
                status >= 500
                    ? "Une erreur interne est survenue."
                    : "La requête n'a pas pu être traitée.";
        };
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatusException(
        ResponseStatusException exception
    ) {

        int status = exception.getStatusCode().value();

        String reason = exception.getReason();

        String message = defaultMessage(status);

        if (
            reason != null
            && SAFE_MESSAGES
                .getOrDefault(status, Set.of())
                .contains(reason)
        ) {
            message = reason;
        }

        ResponseEntity.BodyBuilder response =
            ResponseEntity
                .status(exception.getStatusCode())
                .headers(exception.getHeaders())
                .cacheControl(CacheControl.noStore());

        if (
            status == 401
            && !exception.getHeaders()
                .containsHeader(HttpHeaders.WWW_AUTHENTICATE)
        ) {
            response.header(
                HttpHeaders.WWW_AUTHENTICATE,
                "Bearer"
            );
        }

        return response.body(
            Map.of(
                "status", status,
                "message", message
            )
        );
    }

}