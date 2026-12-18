package ma.enset.beneficiaryservice;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.axonframework.eventsourcing.eventstore.EventStore;
import com.fasterxml.jackson.databind.ObjectMapper;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import java.time.Duration;

@SpringBootTest(properties={
    "axon.axonserver.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:beneficiaries;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc(addFilters=false)
class BeneficiaryIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired BeneficiaryRepository repository;
    @Autowired EventStore eventStore;
    private static final String BODY="""
        {"lastName":"Barou","firstName":"Charaf","rib":"123456789012345678901234","personType":"PHYSICAL"}
        """;
    @Test void createsStoresEventAndProjectsThenReads() throws Exception {
        var pending=mvc.perform(post("/api/beneficiaries").contentType("application/json").content(BODY))
            .andExpect(request().asyncStarted()).andReturn();
        var result=mvc.perform(asyncDispatch(pending)).andExpect(status().isCreated()).andReturn();
        UUID id=UUID.fromString(mapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
        assertThat(eventStore.readEvents(id.toString()).asStream().toList()).hasSize(1);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(repository.findById(id)).isPresent());
        var read=mvc.perform(get("/api/beneficiaries/"+id)).andReturn();
        mvc.perform(asyncDispatch(read)).andExpect(status().isOk()).andExpect(jsonPath("$.rib").value("123456789012345678901234"));
        var list=mvc.perform(get("/api/beneficiaries")).andReturn();
        mvc.perform(asyncDispatch(list)).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").exists());
    }
    @Test void missingBeneficiaryReturns404() throws Exception {
        var result=mvc.perform(get("/api/beneficiaries/"+UUID.randomUUID())).andReturn();
        mvc.perform(asyncDispatch(result)).andExpect(status().isNotFound());
    }
    @Test void malformedRibReturns400() throws Exception {
        mvc.perform(post("/api/beneficiaries").contentType("application/json").content(BODY.replace("123456789012345678901234","123")))
            .andExpect(status().isBadRequest());
    }
    @Test void simulatedRejectionReturns400() throws Exception {
        var result=mvc.perform(post("/api/beneficiaries").contentType("application/json").content(BODY.replace("123456789012345678901234","000000000000000000000000"))).andReturn();
        mvc.perform(asyncDispatch(result)).andExpect(status().isBadRequest());
    }
}
