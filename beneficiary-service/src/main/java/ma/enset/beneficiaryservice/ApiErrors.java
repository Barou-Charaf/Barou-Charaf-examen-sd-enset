package ma.enset.beneficiaryservice;

import java.util.concurrent.*;
import org.axonframework.commandhandling.CommandExecutionException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler({IllegalArgumentException.class, CommandExecutionException.class, CompletionException.class, ExecutionException.class, TimeoutException.class})
    public ResponseEntity<ProblemDetail> handle(Exception error) {
        Throwable cause=error;
        while (true) {
            if (cause instanceof CommandExecutionException commandError
                && commandError.getDetails().filter(BeneficiaryValidationException.CODE::equals).isPresent()) {
                return ResponseEntity.badRequest().body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                    "Bénéficiaire invalide : vérifier les champs et le RIB (validation simulée)."));
            }
            if (cause.getCause() == null) break;
            cause = cause.getCause();
        }
        HttpStatus status=HttpStatus.SERVICE_UNAVAILABLE;
        return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status,
            "Traitement indisponible ; vérifier l'état avant toute nouvelle tentative."));
    }
}
