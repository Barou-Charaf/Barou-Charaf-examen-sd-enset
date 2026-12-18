package ma.enset.creditservice;

import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CreditRepository extends JpaRepository<CreditView, String> {
  List<CreditView> findAllByOwnerIdOrderBySubmittedAtDesc(String ownerId);

  Optional<CreditView> findByReferenceAndOwnerId(String reference, String ownerId);

  List<CreditView> findBySubmittedAtGreaterThanEqualAndSubmittedAtLessThanOrderBySubmittedAtDesc(
      Instant from, Instant to);
}
