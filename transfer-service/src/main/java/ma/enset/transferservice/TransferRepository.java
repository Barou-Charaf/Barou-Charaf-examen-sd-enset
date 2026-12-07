package ma.enset.transferservice;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface TransferRepository extends JpaRepository<TransferView,UUID> {}
