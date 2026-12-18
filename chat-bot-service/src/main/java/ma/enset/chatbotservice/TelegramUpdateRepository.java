package ma.enset.chatbotservice;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TelegramUpdateRepository extends JpaRepository<TelegramUpdate, Long> {
  @Query("select max(u.updateId) from TelegramUpdate u")
  Long latest();
}
