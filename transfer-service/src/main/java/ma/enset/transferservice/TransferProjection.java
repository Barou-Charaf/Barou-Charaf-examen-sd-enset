package ma.enset.transferservice;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.axonframework.eventhandling.EventHandler;
import org.axonframework.queryhandling.QueryHandler;
import org.axonframework.config.ProcessingGroup;
@Component @ProcessingGroup("transfer-projection")
public class TransferProjection {
    private final TransferRepository repository;
    public TransferProjection(TransferRepository repository) { this.repository=repository; }
    @EventHandler @Transactional public void on(TransferCreated e) { repository.save(new TransferView(e)); }
    @EventHandler @Transactional public void on(TransferStatusChanged e) {
        var view=repository.findById(e.id()).orElseThrow(() -> new IllegalStateException("Projection du virement absente"));
        view.changeStatus(e.status());repository.save(view);
    }
    @QueryHandler public TransferQueries.Result handle(TransferQueries.All q) { return new TransferQueries.Result(repository.findAll()); }
    @QueryHandler public TransferView handle(TransferQueries.ById q) { return repository.findById(q.id()).orElse(null); }
}
