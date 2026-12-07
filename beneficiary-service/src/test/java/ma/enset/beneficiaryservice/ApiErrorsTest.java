package ma.enset.beneficiaryservice;
import org.axonframework.commandhandling.CommandExecutionException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;
class ApiErrorsTest {
    @Test void recognizesTransportedBusinessError() {
        var error=new CommandExecutionException("Rejected",new RuntimeException("Remote handler"),BeneficiaryValidationException.CODE);
        assertThat(new ApiErrors().handle(error).getStatusCode().value()).isEqualTo(400);
    }
    @Test void doesNotTreatUnknownRemoteErrorAsValidation() {
        var error=new CommandExecutionException("Unavailable",new RuntimeException("Remote failure"));
        assertThat(new ApiErrors().handle(error).getStatusCode().value()).isEqualTo(503);
    }
}
