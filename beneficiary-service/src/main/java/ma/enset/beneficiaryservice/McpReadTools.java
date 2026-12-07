package ma.enset.beneficiaryservice;

import java.util.*;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional(readOnly=true)
public class McpReadTools {
    private final BeneficiaryRepository repository;
    public McpReadTools(BeneficiaryRepository repository) { this.repository=repository; }
    public record ReadPage(List<BeneficiaryView> items, long total, int limit) {}
    public record ReadResult(boolean found, BeneficiaryView item) {}
    @Tool(name="list_beneficiaries", description="Consulter les 50 premiers beneficiaries par identifiant et le nombre total. Lecture seule ; ne pas présenter une liste tronquée comme exhaustive.")
    public ReadPage list() {
        var page=repository.findAll(PageRequest.of(0,50,Sort.by("id")));
        return new ReadPage(page.getContent(),page.getTotalElements(),50);
    }
    @Tool(name="get_beneficiary", description="Consulter un beneficiary par UUID. Lecture seule. found=false indique une absence dans la projection, qui peut être temporairement en retard.")
    public ReadResult get(@ToolParam(description="UUID exact de l'objet à consulter") String id) {
        return repository.findById(UUID.fromString(id)).map(v -> new ReadResult(true,v)).orElse(new ReadResult(false,null));
    }
}
