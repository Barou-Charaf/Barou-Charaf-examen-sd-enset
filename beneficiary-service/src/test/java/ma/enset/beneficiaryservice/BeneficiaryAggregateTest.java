package ma.enset.beneficiaryservice;

import java.util.UUID;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class BeneficiaryAggregateTest {
    private final AggregateTestFixture<BeneficiaryAggregate> fixture = new AggregateTestFixture<>(BeneficiaryAggregate.class);
    @Test void createsPhysicalPerson() { creates(PersonType.PHYSICAL); }
    @Test void createsLegalPerson() { creates(PersonType.LEGAL); }
    private void creates(PersonType type) {
        UUID id=UUID.randomUUID();
        fixture.givenNoPriorActivity()
            .when(new CreateBeneficiaryCommand(id," Barou "," Charaf ","123456789012345678901234",type))
            .expectSuccessfulHandlerExecution()
            .expectEvents(new BeneficiaryCreated(id,"Barou","Charaf","123456789012345678901234",type));
    }
    @ParameterizedTest @NullAndEmptySource
    @ValueSource(strings={"123", "1234567890123456789012345", "abcdefghijklmnopqrstuvwx", "000000000000000000000000"})
    void rejectsInvalidRib(String rib) {
        fixture.givenNoPriorActivity().when(new CreateBeneficiaryCommand(UUID.randomUUID(),"Barou","Charaf",rib,PersonType.PHYSICAL))
            .expectException(BeneficiaryValidationException.class).expectNoEvents();
    }
    @Test void rejectsMissingType() {
        fixture.givenNoPriorActivity().when(new CreateBeneficiaryCommand(UUID.randomUUID(),"Barou","Charaf","123456789012345678901234",null))
            .expectException(BeneficiaryValidationException.class).expectNoEvents();
    }
    @Test void rejectsBlankName() {
        fixture.givenNoPriorActivity().when(new CreateBeneficiaryCommand(UUID.randomUUID()," ","Charaf","123456789012345678901234",PersonType.PHYSICAL))
            .expectException(BeneficiaryValidationException.class).expectNoEvents();
    }
}
