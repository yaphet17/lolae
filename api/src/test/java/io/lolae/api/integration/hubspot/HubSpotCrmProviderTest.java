package io.lolae.api.integration.hubspot;

import io.lolae.api.crm.CrmProvider.CrmObject;
import io.lolae.api.crm.CrmProvider.CrmObjectType;
import io.lolae.api.crm.CrmProvider.StageOption;
import io.lolae.api.crm.domain.CrmTaskDraft;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HubSpotCrmProviderTest {

    private static final String BASE = "https://api.hubapi.com";

    private RestClient.Builder builder;
    private MockRestServiceServer server;
    private HubSpotCrmProvider provider;

    @BeforeEach
    void setUp() {
        builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        provider = new HubSpotCrmProvider(new HubSpotConfig("tok-123", BASE, "lolae_summary"), builder);
    }

    @Test
    void ensureSummaryProperties_createsOnContactsAndCompanies_andTolerates409() {
        server.expect(requestTo(BASE + "/crm/v3/properties/contacts"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.name").value("lolae_summary"))
                .andExpect(jsonPath("$.fieldType").value("textarea"))
                .andRespond(withSuccess());
        // Already-exists on companies must be swallowed, not thrown.
        server.expect(requestTo(BASE + "/crm/v3/properties/companies"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CONFLICT));

        provider.ensureSummaryProperties();

        server.verify();
    }

    @Test
    void findContactByEmail_parsesTheContact() {
        String body = """
                {"results":[{"id":"501","properties":{
                  "email":"jane@acme.com","firstname":"Jane","lastname":"Doe","jobtitle":"VP Eng"}}]}
                """;
        server.expect(requestTo(BASE + "/crm/v3/objects/contacts/search"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.filterGroups[0].filters[0].propertyName").value("email"))
                .andExpect(jsonPath("$.filterGroups[0].filters[0].value").value("jane@acme.com"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        Optional<CrmObject> contact = provider.findContactByEmail("jane@acme.com");

        assertThat(contact).isPresent();
        assertThat(contact.get().type()).isEqualTo(CrmObjectType.CONTACT);
        assertThat(contact.get().id()).isEqualTo("501");
        assertThat(contact.get().label()).isEqualTo("Jane Doe");
        assertThat(contact.get().property("jobtitle")).isEqualTo("VP Eng");
        server.verify();
    }

    @Test
    void findCompanyByName_emptyResults_returnsEmpty() {
        server.expect(requestTo(BASE + "/crm/v3/objects/companies/search"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));

        assertThat(provider.findCompanyByName("Acme")).isEmpty();
        server.verify();
    }

    @Test
    void updateObject_patchesTheContactWithProperties() {
        server.expect(requestTo(BASE + "/crm/v3/objects/contacts/501"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(jsonPath("$.properties.lolae_summary").value("Latest summary"))
                .andRespond(withSuccess());

        provider.updateObject(CrmObjectType.CONTACT, "501", Map.of("lolae_summary", "Latest summary"));

        server.verify();
    }

    @Test
    void lifecycleStages_parsesVisibleOptionsInFunnelOrder() {
        String body = """
                {"name":"lifecyclestage","options":[
                  {"value":"opportunity","label":"Opportunity","displayOrder":4},
                  {"value":"lead","label":"Lead","displayOrder":1},
                  {"value":"old","label":"Legacy","displayOrder":2,"hidden":true}]}
                """;
        server.expect(requestTo(BASE + "/crm/v3/properties/contacts/lifecyclestage"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        List<StageOption> stages = provider.lifecycleStages(CrmObjectType.CONTACT);

        assertThat(stages).extracting(StageOption::value).containsExactly("lead", "opportunity");
        server.verify();
    }

    @Test
    void createTask_postsSubjectDueOwnerAndContactAssociation() {
        server.expect(requestTo(BASE + "/crm/v3/objects/tasks"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.properties.hs_task_subject").value("Send pricing deck"))
                .andExpect(jsonPath("$.properties.hs_task_priority").value("HIGH"))
                .andExpect(jsonPath("$.properties.hs_task_status").value("NOT_STARTED"))
                .andExpect(jsonPath("$.properties.hubspot_owner_id").value("77"))
                .andExpect(jsonPath("$.associations[0].to.id").value("501"))
                .andExpect(jsonPath("$.associations[0].types[0].associationTypeId").value(204))
                .andRespond(withSuccess());

        provider.createTask(new CrmTaskDraft("Send pricing deck", null,
                Instant.parse("2026-09-04T09:00:00Z"), CrmTaskDraft.Priority.HIGH, "77"),
                CrmObjectType.CONTACT, "501");

        server.verify();
    }
}
