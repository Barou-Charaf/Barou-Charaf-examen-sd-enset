package ma.enset.creditservice;

import static ma.enset.creditservice.CreditMessages.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
public class CreditController {
  private final CreditOperations credits;

  public CreditController(CreditOperations credits) {
    this.credits = credits;
  }

  public record Request(
      @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 15, fraction = 2)
          BigDecimal amount,
      @Min(1) @Max(360) int durationMonths) {}

  public record Decision(@NotNull Status status, @NotBlank @Size(max = 1000) String reason) {}

  @PostMapping("/api/credits")
  @PreAuthorize("hasRole('CLIENT')")
  public ResponseEntity<?> submit(
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader("Idempotency-Key") UUID key,
      @Valid @RequestBody Request body) {
    var reference =
        credits.submit(jwt.getSubject(), body.amount(), body.durationMonths(), key.toString());
    return ResponseEntity.status(201).body(Map.of("reference", reference, "status", "PENDING"));
  }

  @GetMapping("/api/credits")
  @PreAuthorize("hasRole('CLIENT')")
  public List<CreditView> mine(@AuthenticationPrincipal Jwt jwt) {
    return credits.mine(jwt.getSubject());
  }

  @GetMapping("/api/credits/{reference}")
  @PreAuthorize("hasRole('CLIENT')")
  public CreditView detail(@AuthenticationPrincipal Jwt jwt, @PathVariable String reference) {
    return credits.mine(jwt.getSubject(), reference);
  }

  @GetMapping("/api/advisor/credits")
  @PreAuthorize("hasRole('ADVISOR')")
  public CreditOperations.Dashboard dashboard(
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(required = false) Status status) {
    return credits.dashboard(from, to, status);
  }

  @PatchMapping("/api/advisor/credits/{reference}/decision")
  @PreAuthorize("hasRole('ADVISOR')")
  public ResponseEntity<Void> decide(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String reference,
      @Valid @RequestBody Decision decision) {
    credits.decide(reference, decision.status(), decision.reason(), jwt.getSubject());
    return ResponseEntity.noContent().build();
  }
}
