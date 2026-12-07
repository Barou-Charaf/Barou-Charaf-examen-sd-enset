package ma.enset.transferservice;
import java.util.UUID;
import java.math.BigDecimal;
import java.time.Instant;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.EnumSource;
class TransferAggregateTest {
    final UUID id=UUID.randomUUID(), beneficiary=UUID.randomUUID();
    final Instant date=Instant.parse("2026-01-01T00:00:00Z");
    final String rib="123456789012345678901234";
    org.axonframework.test.aggregate.FixtureConfiguration<TransferAggregate> fixture(boolean exists) {
        return new AggregateTestFixture<>(TransferAggregate.class).registerInjectableResource((BeneficiaryLookup) value -> exists);
    }
    CreateTransferCommand command(String amount) { return new CreateTransferCommand(id,beneficiary,rib,new BigDecimal(amount),"Test",date,TransferType.NORMAL); }
    TransferCreated created() { return new TransferCreated(id,beneficiary,rib,new BigDecimal("101"),"Test",date,TransferType.NORMAL); }
    @ParameterizedTest @ValueSource(strings={"100.01","10000"}) void acceptsValidAmount(String amount) {
        fixture(true).givenNoPriorActivity().when(command(amount)).expectSuccessfulHandlerExecution()
            .expectEvents(new TransferCreated(id,beneficiary,rib,new BigDecimal(amount),"Test",date,TransferType.NORMAL));
    }
    @ParameterizedTest @ValueSource(strings={"-1","0","99.99","100","10000.01","101.001"}) void rejectsAmount(String amount) {
        fixture(true).givenNoPriorActivity().when(command(amount)).expectException(TransferException.class).expectNoEvents();
    }
    @Test void rejectsUnknownBeneficiary() {
        fixture(false).givenNoPriorActivity().when(command("101")).expectException(TransferException.class).expectNoEvents();
    }
    @Test void failsClosedWhenBeneficiaryUnavailable() {
        var f=new AggregateTestFixture<>(TransferAggregate.class);
        f.registerInjectableResource((BeneficiaryLookup) value -> { throw new TransferException("DEPENDENCY_UNAVAILABLE","Unavailable"); });
        f.givenNoPriorActivity().when(command("101")).expectException(TransferException.class).expectNoEvents();
    }
    @ParameterizedTest @EnumSource(value=TransferStatus.class,names={"EXECUTED","REJECTED","CANCELED"}) void acceptsTerminalTransition(TransferStatus status) {
        fixture(true).given(created()).when(new ChangeTransferStatusCommand(id,status)).expectSuccessfulHandlerExecution()
            .expectEvents(new TransferStatusChanged(id,status));
    }
    @ParameterizedTest @EnumSource(value=TransferStatus.class,names={"EXECUTED","REJECTED","CANCELED"}) void rejectsEveryTransitionFromTerminal(TransferStatus status) {
        for(var target:TransferStatus.values()) fixture(true).given(created(),new TransferStatusChanged(id,status))
            .when(new ChangeTransferStatusCommand(id,target)).expectException(TransferException.class).expectNoEvents();
    }
    @Test void rejectsPendingToPending() {
        fixture(true).given(created()).when(new ChangeTransferStatusCommand(id,TransferStatus.PENDING)).expectException(TransferException.class).expectNoEvents();
    }
}
