package ma.enset.common;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record CreditEvent(
    int schemaVersion,
    UUID eventId,
    String type,
    String reference,
    String ownerId,
    BigDecimal amount,
    int durationMonths,
    String status,
    String reason,
    Instant submittedAt,
    Instant decidedAt,
    Instant occurredAt) {}
