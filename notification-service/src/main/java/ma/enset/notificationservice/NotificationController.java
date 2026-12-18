package ma.enset.notificationservice;

import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("hasRole('CLIENT')")
public class NotificationController {
  private final NotificationRepository repository;

  public NotificationController(NotificationRepository repository) {
    this.repository = repository;
  }

  @GetMapping
  public List<Notification> mine(@AuthenticationPrincipal Jwt jwt) {
    return repository.findByOwnerIdOrderByDecidedAtDesc(jwt.getSubject());
  }

  @PatchMapping("/{id}/read")
  @Transactional
  public ResponseEntity<Void> read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    var notification =
        repository
            .findByEventIdAndOwnerId(id, jwt.getSubject())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    if (notification.readAt == null) notification.readAt = Instant.now();
    repository.save(notification);
    return ResponseEntity.noContent().build();
  }
}
