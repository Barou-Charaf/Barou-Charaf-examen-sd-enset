package ma.enset.chatbotservice;

import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TelegramLinks {
  private final TelegramLinkRepository repository;
  private final String username;
  private final Clock clock;

  @org.springframework.beans.factory.annotation.Autowired
  public TelegramLinks(
      TelegramLinkRepository repository, @Value("${telegram.bot.username:}") String username) {
    this(repository, username, Clock.systemUTC());
  }

  TelegramLinks(TelegramLinkRepository repository, String username, Clock clock) {
    this.repository = repository;
    this.username = username.strip().replaceFirst("^@", "");
    this.clock = clock;
  }

  static String hash(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256")
                  .digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException();
    }
  }

  @Transactional
  public LinkToken create(String owner) {
    if (username.isBlank())
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "Telegram bot not configured");
    var link = repository.lockOwner(owner).orElseGet(() -> new TelegramLink(owner));
    if (link.telegramId != null)
      throw new ResponseStatusException(
          HttpStatus.CONFLICT, "Unlink the current Telegram account first");
    byte[] entropy = new byte[32];
    new SecureRandom().nextBytes(entropy);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
    link.tokenHash = hash(token);
    link.tokenExpiresAt = clock.instant().plusSeconds(300);
    repository.saveAndFlush(link);
    return new LinkToken("https://t.me/" + username + "?start=link_" + token, link.tokenExpiresAt);
  }

  @Transactional
  public String redeem(String token, long telegramId) {
    if (token.length() > 100) return "Code de liaison invalide.";
    var candidate = repository.findByTokenHash(hash(token));
    if (candidate.isEmpty())
      return "Code invalide ou déjà utilisé. Générez un nouveau lien depuis votre espace bancaire.";
    var link = candidate.get();
    if (link.tokenExpiresAt == null || !clock.instant().isBefore(link.tokenExpiresAt))
      return "Ce lien a expiré. Générez un nouveau lien depuis votre espace bancaire.";
    if (link.telegramId != null || repository.findByTelegramId(telegramId).isPresent())
      return "Ce compte est déjà lié. Dissociez-le depuis votre espace bancaire avant de"
                 + " recommencer.";
    link.telegramId = telegramId;
    link.linkedAt = clock.instant();
    link.tokenHash = null;
    link.tokenExpiresAt = null;
    repository.saveAndFlush(link);
    return "Compte lié. /credit pour demander un crédit, /suivi pour suivre vos demandes, /annuler"
               + " pour abandonner une conversation.";
  }

  @Transactional
  public void unlink(String owner) {
    repository
        .lockOwner(owner)
        .ifPresent(
            l -> {
              l.telegramId = null;
              l.tokenHash = null;
              l.tokenExpiresAt = null;
              l.linkedAt = null;
              repository.save(l);
            });
  }

  @Transactional(readOnly = true)
  public Map<String, Object> status(String owner) {
    return repository
        .findById(owner)
        .map(l -> Map.<String, Object>of("linked", l.telegramId != null, "botUsername", username))
        .orElse(Map.of("linked", false, "botUsername", username));
  }

  public record LinkToken(String url, Instant expiresAt) {}
}
