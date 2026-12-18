package ma.enset.creditservice;

import org.axonframework.commandhandling.CommandExecutionException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class CreditErrors {
  @ExceptionHandler(CommandExecutionException.class)
  ResponseEntity<ProblemDetail> command(CommandExecutionException e) {
    String code = e.getDetails().map(Object::toString).orElse("CREDIT_UNAVAILABLE");
    HttpStatus status =
        switch (code) {
          case "INVALID_CREDIT", "INVALID_DECISION" -> HttpStatus.BAD_REQUEST;
          case "IDEMPOTENCY_CONFLICT", "ALREADY_DECIDED" -> HttpStatus.CONFLICT;
          default -> HttpStatus.SERVICE_UNAVAILABLE;
        };
    return ResponseEntity.status(status).body(ProblemDetail.forStatusAndDetail(status, code));
  }

  @ExceptionHandler(IllegalArgumentException.class)
  ResponseEntity<ProblemDetail> invalid() {
    return ResponseEntity.badRequest()
        .body(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid arguments"));
  }
}
