package ma.enset.transferservice;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.stereotype.Component;
@Component
public class AxonBeneficiaryLookup implements BeneficiaryLookup {
    private final QueryGateway queries;
    public AxonBeneficiaryLookup(QueryGateway queries) { this.queries=queries; }
    public boolean exists(UUID id) {
        try { return Boolean.TRUE.equals(queries.query("beneficiary.exists",id,Boolean.class).get(5,TimeUnit.SECONDS)); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new TransferException("DEPENDENCY_UNAVAILABLE","Lecture bénéficiaire interrompue"); }
        catch (Exception e) { throw new TransferException("DEPENDENCY_UNAVAILABLE","Lecture bénéficiaire indisponible"); }
    }
}
