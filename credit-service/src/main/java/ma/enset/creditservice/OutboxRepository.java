package ma.enset.creditservice;

import jakarta.persistence.LockModeType;
import java.util.*;
import org.springframework.data.jpa.repository.*;

public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {
  boolean existsByEventId(UUID eventId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  List<OutboxEvent> findTop50ByPublishedFalseOrderBySequenceAsc();
}
