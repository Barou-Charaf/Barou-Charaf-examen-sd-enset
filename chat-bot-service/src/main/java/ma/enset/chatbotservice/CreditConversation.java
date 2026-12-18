package ma.enset.chatbotservice;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "telegram_conversation")
public class CreditConversation {
  public enum Stage {
    AMOUNT,
    DURATION,
    CONFIRM,
    SUBMITTING,
    DONE,
    CANCELED
  }

  @Id public Long telegramId;
  public String ownerId;
  public String bootId;
  public Instant linkedAt;

  @Enumerated(EnumType.STRING)
  public Stage stage;

  @Column(precision = 19, scale = 2)
  public BigDecimal amount;

  public Integer durationMonths;
  public String confirmationId;
  public Instant expiresAt;
  public String reference;

  public CreditConversation() {}

  public static CreditConversation begin(long telegramId, String owner, String boot, Instant now) {
    var c = new CreditConversation();
    c.telegramId = telegramId;
    c.ownerId = owner;
    c.bootId = boot;
    c.stage = Stage.AMOUNT;
    c.expiresAt = now.plusSeconds(600);
    return c;
  }

  public boolean active(Instant now, String boot) {
    return boot.equals(bootId)
        && expiresAt != null
        && now.isBefore(expiresAt)
        && stage != Stage.CANCELED
        && stage != Stage.DONE;
  }

  public Reply input(String text, boolean callback, Instant now, String boot) {
    if (!active(now, boot)) {
      stage = Stage.CANCELED;
      return new Reply(
          "Conversation expirée ou interrompue. Aucune nouvelle demande envoyée. Utilisez /credit.",
          false,
          false);
    }
    if (text.equalsIgnoreCase("/annuler") || text.equalsIgnoreCase("/cancel")) {
      stage = Stage.CANCELED;
      return new Reply("Demande abandonnée. Aucun crédit créé.", false, false);
    }
    if (callback) {
      if (stage != Stage.CONFIRM || !text.equals("confirm:" + confirmationId))
        return new Reply("Confirmation invalide ou déjà traitée.", false, false);
      stage = Stage.SUBMITTING;
      return new Reply("Confirmation reçue.", true, false);
    }
    try {
      if (stage == Stage.AMOUNT) {
        String value = text.trim().replace(',', '.');
        if (!value.matches("[0-9]{1,15}(\\.[0-9]{1,2})?")) throw new IllegalArgumentException();
        var parsed = new BigDecimal(value);
        if (parsed.signum() <= 0) throw new IllegalArgumentException();
        amount = parsed;
        stage = Stage.DURATION;
        return new Reply("Pour quelle durée, en mois ? (1 à 360)", false, false);
      }
      if (stage == Stage.DURATION) {
        int duration = Integer.parseInt(text.trim());
        if (duration < 1 || duration > 360) throw new IllegalArgumentException();
        durationMonths = duration;
        confirmationId = UUID.randomUUID().toString();
        stage = Stage.CONFIRM;
        return new Reply(
            "Récapitulatif : "
                + amount.toPlainString()
                + " MAD sur "
                + duration
                + " mois. Confirmez avec le bouton ci-dessous ou utilisez /annuler. Aucun crédit"
                + " n’est encore créé.",
            false,
            true);
      }
    } catch (IllegalArgumentException e) {
      return new Reply(
          stage == Stage.AMOUNT
              ? "Montant invalide : nombre positif, au maximum deux décimales."
              : "Durée invalide : entier de 1 à 360 mois.",
          false,
          false);
    }
    return new Reply(
        "Utilisez le bouton de confirmation ou /annuler. Une réponse libre ne soumet pas la"
            + " demande.",
        false,
        stage == Stage.CONFIRM);
  }

  public record Reply(String text, boolean submit, boolean showConfirmation) {}
}
