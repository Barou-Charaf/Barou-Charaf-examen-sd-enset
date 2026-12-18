package ma.enset.chatbotservice;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "telegram_link",
    uniqueConstraints = {
      @UniqueConstraint(columnNames = "telegramId"),
      @UniqueConstraint(columnNames = "tokenHash")
    })
public class TelegramLink {
  @Id public String ownerId;
  @Version public long version;
  public Long telegramId;
  public String tokenHash;
  public Instant tokenExpiresAt;
  public Instant linkedAt;

  protected TelegramLink() {}

  public TelegramLink(String owner) {
    ownerId = owner;
  }
}
