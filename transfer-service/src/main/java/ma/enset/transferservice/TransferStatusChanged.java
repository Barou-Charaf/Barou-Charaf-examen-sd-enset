package ma.enset.transferservice;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
public record TransferStatusChanged(UUID id, TransferStatus status) {}
