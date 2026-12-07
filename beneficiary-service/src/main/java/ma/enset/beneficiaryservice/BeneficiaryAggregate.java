package ma.enset.beneficiaryservice;

import java.util.UUID;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.spring.stereotype.Aggregate;
import static org.axonframework.modelling.command.AggregateLifecycle.apply;

@Aggregate
public class BeneficiaryAggregate {
    @AggregateIdentifier private UUID id;
    private String lastName, firstName, rib;
    private PersonType personType;
    protected BeneficiaryAggregate() {}
    @CommandHandler
    public BeneficiaryAggregate(CreateBeneficiaryCommand c) {
        if (c.id() == null || c.personType() == null || invalidName(c.lastName()) || invalidName(c.firstName()))
            throw new BeneficiaryValidationException("Identifiant, nom, prénom et type obligatoires (noms : 100 caractères maximum)");
        if (!validateRibWithSimulatedService(c.rib()))
            throw new BeneficiaryValidationException("RIB refusé par la validation simulée");
        apply(new BeneficiaryCreated(c.id(), c.lastName().trim(), c.firstName().trim(), c.rib(), c.personType()));
    }
    private boolean invalidName(String value) { return value == null || value.isBlank() || value.length() > 100; }
    // Simulation déterministe uniquement : aucun contrôle de clé bancaire réel.
    private boolean validateRibWithSimulatedService(String rib) {
        return rib != null && rib.matches("[0-9]{24}") && !rib.equals("000000000000000000000000");
    }
    @EventSourcingHandler
    public void on(BeneficiaryCreated e) {
        id=e.id(); lastName=e.lastName(); firstName=e.firstName(); rib=e.rib(); personType=e.personType();
    }
}
