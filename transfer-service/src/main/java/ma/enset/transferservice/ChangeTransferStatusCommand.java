package ma.enset.transferservice;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
public record ChangeTransferStatusCommand(@org.axonframework.modelling.command.TargetAggregateIdentifier UUID id, TransferStatus status) {}
