package ma.enset.beneficiaryservice;

import jakarta.persistence.*;
import java.util.UUID;
@Entity
@Table(name="beneficiary_view")
public class BeneficiaryView {
    @Id private UUID id;
    @Column(nullable=false, length=100) private String lastName;
    @Column(nullable=false, length=100) private String firstName;
    @Column(nullable=false, length=24) private String rib;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private PersonType personType;
    protected BeneficiaryView() {}
    public BeneficiaryView(BeneficiaryCreated e) { id=e.id();lastName=e.lastName();firstName=e.firstName();rib=e.rib();personType=e.personType(); }
    public UUID getId() { return id; }
    public String getLastName() { return lastName; }
    public String getFirstName() { return firstName; }
    public String getRib() { return rib; }
    public PersonType getPersonType() { return personType; }
}
