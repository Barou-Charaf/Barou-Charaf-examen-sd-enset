package ma.enset.transferservice;
import java.util.UUID;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
@SpringBootTest(properties={"axon.axonserver.enabled=false","spring.datasource.url=jdbc:h2:mem:transfers;DB_CLOSE_DELAY=-1",
"spring.datasource.driver-class-name=org.h2.Driver","spring.datasource.username=sa","spring.datasource.password=","spring.jpa.hibernate.ddl-auto=create-drop"})
@AutoConfigureMockMvc(addFilters=false)
@Import(TransferIntegrationTest.LookupConfig.class)
class TransferIntegrationTest {
    @TestConfiguration static class LookupConfig {
        @Bean @Primary BeneficiaryLookup beneficiaryLookup() { return id -> true; }
    }
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired TransferRepository repository;
    @Test void createsProjectsUpdatesAndRejectsSecondTransition() throws Exception {
        String body="""
        {"beneficiaryId":"00000000-0000-0000-0000-000000000001","sourceRib":"123456789012345678901234","amount":101,"description":"Test","type":"INSTANT"}
        """;
        var pending=mvc.perform(post("/api/transfers").contentType("application/json").content(body)).andReturn();
        var result=mvc.perform(asyncDispatch(pending)).andExpect(status().isCreated()).andReturn();
        UUID id=UUID.fromString(mapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(repository.findById(id)).isPresent());
        var update=mvc.perform(patch("/api/transfers/"+id+"/status").contentType("application/json").content("{\"status\":\"EXECUTED\"}")).andReturn();
        mvc.perform(asyncDispatch(update)).andExpect(status().isNoContent());
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(repository.findById(id).orElseThrow().getStatus()).isEqualTo(TransferStatus.EXECUTED));
        var second=mvc.perform(patch("/api/transfers/"+id+"/status").contentType("application/json").content("{\"status\":\"CANCELED\"}")).andReturn();
        mvc.perform(asyncDispatch(second)).andExpect(status().isConflict());
        var read=mvc.perform(get("/api/transfers/"+id)).andReturn();
        mvc.perform(asyncDispatch(read)).andExpect(jsonPath("$.status").value("EXECUTED"));
        var list=mvc.perform(get("/api/transfers")).andReturn();
        mvc.perform(asyncDispatch(list)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").exists());
    }
    @Test void unknownTransferReturns404() throws Exception {
        var r=mvc.perform(patch("/api/transfers/"+UUID.randomUUID()+"/status").contentType("application/json").content("{\"status\":\"EXECUTED\"}")).andReturn();
        mvc.perform(asyncDispatch(r)).andExpect(status().isNotFound());
    }
}
