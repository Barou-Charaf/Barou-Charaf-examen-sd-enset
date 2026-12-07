package ma.enset.transferservice;

import java.util.concurrent.*;
import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler({CommandExecutionException.class, AggregateNotFoundException.class, CompletionException.class, ExecutionException.class, TimeoutException.class})
    public ResponseEntity<ProblemDetail> handle(Exception error) {
        Throwable cause=error;
        while(cause!=null) {
            if(cause instanceof CommandExecutionException e && e.getDetails().isPresent()) {
                String code=String.valueOf(e.getDetails().get());
                HttpStatus status=switch(code) {
                    case "INVALID_TRANSFER", "INSUFFICIENT_BALANCE", "BENEFICIARY_NOT_FOUND" -> HttpStatus.BAD_REQUEST;
                    case "INVALID_TRANSITION" -> HttpStatus.CONFLICT;
                    case "TRANSFER_NOT_FOUND" -> HttpStatus.NOT_FOUND;
                    default -> HttpStatus.SERVICE_UNAVAILABLE;
                };
                return response(status,code);
            }
            if(cause instanceof AggregateNotFoundException) return response(HttpStatus.NOT_FOUND,"TRANSFER_NOT_FOUND");
            cause=cause.getCause();
        }
        return response(HttpStatus.SERVICE_UNAVAILABLE,"Traitement indisponible ; vérifier le résultat avant de réessayer.");
    }
    private ResponseEntity<ProblemDetail> response(HttpStatus status,String detail) { return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status,detail)); }
}
