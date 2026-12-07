package ma.enset.transferservice;

import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;
import static org.axonframework.modelling.command.AggregateLifecycle.apply;
@Aggregate
public class TransferAggregate {
    @AggregateIdentifier private UUID id;
    private UUID beneficiaryId;
    private String sourceRib, description;
    private BigDecimal amount;
    private Instant date;
    private TransferType type;
    private TransferStatus status;
    protected TransferAggregate() {}
    @CommandHandler
    public TransferAggregate(CreateTransferCommand c, BeneficiaryLookup beneficiaries) {
        if(c.id()==null || c.beneficiaryId()==null || c.date()==null || c.type()==null
            || c.sourceRib()==null || !c.sourceRib().matches("[0-9]{24}")
            || c.description()==null || c.description().isBlank() || c.description().length()>500
            || c.amount()==null || c.amount().compareTo(new BigDecimal("100"))<=0
            || c.amount().stripTrailingZeros().scale()>2 || c.amount().precision()>19)
            throw new TransferException("INVALID_TRANSFER","Données du virement invalides");
        if(!hasSufficientSimulatedBalance(c.sourceRib(),c.amount()))
            throw new TransferException("INSUFFICIENT_BALANCE","Solde simulé insuffisant");
        if(!beneficiaries.exists(c.beneficiaryId()))
            throw new TransferException("BENEFICIARY_NOT_FOUND","Bénéficiaire absent de la projection");
        apply(new TransferCreated(c.id(),c.beneficiaryId(),c.sourceRib(),c.amount(),c.description().trim(),c.date(),c.type()));
    }
    // Aucun débit ni réservation réelle : solde fixe de démonstration.
    private boolean hasSufficientSimulatedBalance(String rib, BigDecimal amount) {
        return !rib.equals("000000000000000000000000") && amount.compareTo(new BigDecimal("10000.00"))<=0;
    }
    @CommandHandler
    public void handle(ChangeTransferStatusCommand c) {
        if(c.status()==null) throw new TransferException("INVALID_TRANSFER","État obligatoire");
        if(status!=TransferStatus.PENDING || c.status()==TransferStatus.PENDING)
            throw new TransferException("INVALID_TRANSITION","Transition interdite");
        apply(new TransferStatusChanged(id,c.status()));
    }
    @EventSourcingHandler public void on(TransferCreated e) {
        id=e.id();beneficiaryId=e.beneficiaryId();sourceRib=e.sourceRib();amount=e.amount();description=e.description();date=e.date();type=e.type();status=TransferStatus.PENDING;
    }
    @EventSourcingHandler public void on(TransferStatusChanged e) { status=e.status(); }
}
