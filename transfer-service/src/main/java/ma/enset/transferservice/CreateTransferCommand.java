package ma.enset.transferservice;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
public record CreateTransferCommand(UUID id, UUID beneficiaryId, String sourceRib, BigDecimal amount, String description, Instant date, TransferType type) {}
