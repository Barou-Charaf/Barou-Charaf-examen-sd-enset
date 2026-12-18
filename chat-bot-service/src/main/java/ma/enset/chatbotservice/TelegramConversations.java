package ma.enset.chatbotservice;

import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TelegramConversations {
  private final TelegramLinks links;
  private final TelegramLinkRepository mappings;
  private final ConversationRepository conversations;
  private final TelegramUpdateRepository updates;
  private final CreditTools tools;
  private final String bootId = UUID.randomUUID().toString();

  public TelegramConversations(
      TelegramLinks links,
      TelegramLinkRepository mappings,
      ConversationRepository conversations,
      TelegramUpdateRepository updates,
      CreditTools tools) {
    this.links = links;
    this.mappings = mappings;
    this.conversations = conversations;
    this.updates = updates;
    this.tools = tools;
  }

  public record Answer(String text, String confirmationId) {}

  @Transactional
  public Answer handle(long updateId, long userId, String text, boolean callback) {
    if (updates.existsById(updateId)) return null;
    updates.saveAndFlush(new TelegramUpdate(updateId));
    if (!callback && text.startsWith("/start link_"))
      return new Answer(links.redeem(text.substring(12).trim(), userId), null);
    var mapping = mappings.findByTelegramId(userId);
    if (mapping.isEmpty())
      return new Answer("Liez d’abord Telegram depuis votre espace bancaire authentifié.", null);
    String owner = mapping.get().ownerId;
    if (!callback && (text.equals("/suivi") || text.equals("/track"))) {
      try {
        var rows = tools.track(owner);
        StringBuilder out = new StringBuilder("Vos demandes de crédit :\n");
        for (var row : rows) {
          out.append(row.path("reference").asText())
              .append(" · ")
              .append(row.path("amount").asText())
              .append(" MAD · ")
              .append(row.path("status").asText())
              .append('\n');
          if (out.length() > 3000) break;
        }
        if (rows.isEmpty()) out.append("Aucune demande.");
        return new Answer(out.toString(), null);
      } catch (Exception e) {
        return new Answer("Suivi temporairement indisponible. Réessayez /suivi.", null);
      }
    }
    var existing = conversations.locked(userId);
    if (!callback && text.equals("/credit")) {
      var c = existing.orElseGet(CreditConversation::new);
      c.telegramId = userId;
      c.ownerId = owner;
      c.bootId = bootId;
      c.linkedAt = mapping.get().linkedAt;
      c.stage = CreditConversation.Stage.AMOUNT;
      c.amount = null;
      c.durationMonths = null;
      c.confirmationId = null;
      c.reference = null;
      c.expiresAt = Instant.now().plusSeconds(600);
      conversations.save(c);
      return new Answer(
          "Quel montant souhaitez-vous demander en MAD ? /annuler pour abandonner.", null);
    }
    if (existing.isEmpty()
        || (!owner.equals(existing.get().ownerId)
            || !Objects.equals(mapping.get().linkedAt, existing.get().linkedAt)))
      return new Answer(
          "/credit pour une nouvelle demande, /suivi pour consulter vos crédits.", null);
    var c = existing.get();
    var reply = c.input(text, callback, Instant.now(), bootId);
    if (reply.submit()) {
      // The mapping row stays locked through submission. owner comes ONLY from the verified link.
      try {
        c.reference = tools.submit(owner, c.amount, c.durationMonths, c.confirmationId);
        c.stage = CreditConversation.Stage.DONE;
        conversations.save(c);
        return new Answer(
            "Demande enregistrée. Référence : "
                + c.reference
                + ". Statut : PENDING. /suivi pour la retrouver.",
            null);
      } catch (Exception e) {
        c.stage = CreditConversation.Stage.CANCELED;
        conversations.save(c);
        return new Answer(
            "La confirmation a été envoyée mais son résultat est incertain. Consultez /suivi avant"
                + " de recommencer ; aucun nouvel envoi automatique ne sera effectué.",
            null);
      }
    }
    conversations.save(c);
    return new Answer(reply.text(), reply.showConfirmation() ? c.confirmationId : null);
  }
}
