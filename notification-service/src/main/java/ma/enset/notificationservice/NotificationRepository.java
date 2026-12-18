package ma.enset.notificationservice;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {
  List<Notification> findByOwnerIdOrderByDecidedAtDesc(String ownerId);

  Optional<Notification> findByEventIdAndOwnerId(UUID eventId, String ownerId);
}
