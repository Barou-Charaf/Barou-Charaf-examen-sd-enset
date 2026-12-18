package ma.enset.chatbotservice;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/telegram")
@PreAuthorize("hasRole('CLIENT')")
public class TelegramController {
  private final TelegramLinks links;

  public TelegramController(TelegramLinks links) {
    this.links = links;
  }

  @GetMapping
  public Map<String, Object> status(@AuthenticationPrincipal Jwt jwt) {
    return links.status(jwt.getSubject());
  }

  @PostMapping("/link-token")
  public TelegramLinks.LinkToken token(@AuthenticationPrincipal Jwt jwt) {
    return links.create(jwt.getSubject());
  }

  @DeleteMapping
  public void unlink(@AuthenticationPrincipal Jwt jwt) {
    links.unlink(jwt.getSubject());
  }
}
