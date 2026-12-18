package ma.enset.chatbotservice;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface TelegramLinkRepository extends JpaRepository<TelegramLink, String> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select l from TelegramLink l where l.ownerId=:owner")
  Optional<TelegramLink> lockOwner(@Param("owner") String owner);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<TelegramLink> findByTokenHash(String hash);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<TelegramLink> findByTelegramId(Long telegramId);
}
