package ma.enset.chatbotservice;

import jakarta.persistence.*;

@Entity
@Table(name = "telegram_processed_update")
public class TelegramUpdate {
  @Id public Long updateId;

  protected TelegramUpdate() {}

  public TelegramUpdate(long id) {
    updateId = id;
  }
}
