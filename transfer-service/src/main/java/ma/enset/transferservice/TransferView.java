package ma.enset.transferservice;

import jakarta.persistence.*;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
@Entity @Table(name="transfer_view")
public class TransferView {
    @Id private UUID id;
    @Column(nullable=false) private UUID beneficiaryId;
    @Column(nullable=false,length=24) private String sourceRib;
    @Column(nullable=false,precision=19,scale=2) private BigDecimal amount;
    @Column(nullable=false,length=500) private String description;
    @Column(nullable=false) private Instant date;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private TransferType type;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private TransferStatus status;
    protected TransferView() {}
    public TransferView(TransferCreated e) { id=e.id();beneficiaryId=e.beneficiaryId();sourceRib=e.sourceRib();amount=e.amount();description=e.description();date=e.date();type=e.type();status=TransferStatus.PENDING; }
    public void changeStatus(TransferStatus value) { status=value; }
    public UUID getId() { return id; }
    public UUID getBeneficiaryId() { return beneficiaryId; }
    public String getSourceRib() { return sourceRib; }
    public BigDecimal getAmount() { return amount; }
    public String getDescription() { return description; }
    public Instant getDate() { return date; }
    public TransferType getType() { return type; }
    public TransferStatus getStatus() { return status; }
}
