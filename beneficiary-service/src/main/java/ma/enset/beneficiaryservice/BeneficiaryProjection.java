package ma.enset.beneficiaryservice;

import java.util.*;
import org.axonframework.eventhandling.*;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.queryhandling.QueryHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
@Component
@ProcessingGroup("beneficiary-projection")
public class BeneficiaryProjection {
    private final BeneficiaryRepository repository;
    public BeneficiaryProjection(BeneficiaryRepository repository) { this.repository=repository; }
    @EventHandler @Transactional
    public void on(BeneficiaryCreated e) { repository.save(new BeneficiaryView(e)); }
    @QueryHandler(queryName="beneficiary.exists")
    public boolean exists(UUID id) { return repository.existsById(id); }
    @QueryHandler
    public BeneficiaryList handle(BeneficiaryQueries.All q) { return new BeneficiaryList(repository.findAll()); }
    @QueryHandler
    public BeneficiaryView handle(BeneficiaryQueries.ById q) { return repository.findById(q.id()).orElse(null); }
}
