package ma.enset.chatbotservice;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ConversationRepository extends JpaRepository<CreditConversation, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select c from CreditConversation c where c.telegramId=:id")
  Optional<CreditConversation> locked(@Param("id") Long id);
}
