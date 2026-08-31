package io.lolae.api.integration.hubspot;

import io.lolae.api.crm.CrmProvider;
import io.lolae.api.crm.domain.CrmTaskDraft;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * HubSpot adapter for the {@link CrmProvider} port — REST v3/v4 via Spring {@link RestClient}, no HubSpot
 * SDK (keeps the ports-and-adapters guard green). Authenticates with a Private App access token. Fails fast
 * in the constructor when the token is blank so a misconfigured live provider never silently no-ops.
 */
public class HubSpotCrmProvider implements CrmProvider {

    private static final List<String> CONTACT_PROPS = List.of("email", "firstname", "lastname", "jobtitle",
            "company", "lifecyclestage", "hubspot_owner_id");
    private static final List<String> COMPANY_PROPS = List.of("name", "domain", "lifecyclestage", "hubspot_owner_id");

    // HubSpot default (HUBSPOT_DEFINED) association type ids from a task to the object it belongs to.
    private static final int TASK_TO_CONTACT = 204;
    private static final int TASK_TO_COMPANY = 192;

    private final HubSpotConfig config;
    private final RestClient client;

    public HubSpotCrmProvider(HubSpotConfig config) {
        this(config, RestClient.builder());
    }

    HubSpotCrmProvider(HubSpotConfig config, RestClient.Builder builder) {
        require(config.accessToken(), "access token");
        this.config = config;
        this.client = builder
                .baseUrl(config.baseUrl())
                .defaultHeader("Authorization", "Bearer " + config.accessToken())
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public void ensureSummaryProperties() {
        ensureProperty("contacts", "contactinformation");
        ensureProperty("companies", "companyinformation");
    }

    @Override
    public Optional<CrmObject> findContactByEmail(String email) {
        return search("contacts", "email", email, CONTACT_PROPS)
                .map(node -> contact(node));
    }

    @Override
    public Optional<CrmObject> findCompanyByDomain(String domain) {
        return search("companies", "domain", domain, COMPANY_PROPS).map(this::company);
    }

    @Override
    public Optional<CrmObject> findCompanyByName(String name) {
        return search("companies", "name", name, COMPANY_PROPS).map(this::company);
    }

    @Override
    public List<CrmObject> contactsOfCompany(String companyId) {
        JsonNode associations = client.get()
                .uri("/crm/v4/objects/companies/{id}/associations/contacts", companyId)
                .retrieve()
                .body(JsonNode.class);
        List<String> ids = new ArrayList<>();
        if (associations != null) {
            for (JsonNode result : associations.path("results")) {
                String id = result.path("toObjectId").asString(null);
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> inputs = ids.stream().map(id -> Map.<String, Object>of("id", id)).toList();
        JsonNode batch = client.post()
                .uri("/crm/v3/objects/contacts/batch/read")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("properties", requestedProps(CONTACT_PROPS), "inputs", inputs))
                .retrieve()
                .body(JsonNode.class);
        List<CrmObject> contacts = new ArrayList<>();
        if (batch != null) {
            for (JsonNode node : batch.path("results")) {
                contacts.add(contact(node));
            }
        }
        return contacts;
    }

    @Override
    public List<StageOption> lifecycleStages(CrmObjectType objectType) {
        JsonNode property = client.get()
                .uri("/crm/v3/properties/{obj}/lifecyclestage", objectPath(objectType))
                .retrieve()
                .body(JsonNode.class);
        List<StageOption> stages = new ArrayList<>();
        if (property != null) {
            for (JsonNode option : property.path("options")) {
                if (option.path("hidden").asBoolean(false)) {
                    continue;
                }
                String value = option.path("value").asString(null);
                if (value != null) {
                    stages.add(new StageOption(value, option.path("label").asString(value),
                            option.path("displayOrder").asInt(Integer.MAX_VALUE)));
                }
            }
        }
        stages.sort(Comparator.comparingInt(StageOption::displayOrder));
        return stages;
    }

    @Override
    public void updateObject(CrmObjectType objectType, String objectId, Map<String, String> properties) {
        client.patch()
                .uri("/crm/v3/objects/{obj}/{id}", objectPath(objectType), objectId)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("properties", properties))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void createTask(CrmTaskDraft task, CrmObjectType associatedType, String associatedObjectId) {
        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("hs_task_subject", task.title());
        properties.put("hs_task_status", "NOT_STARTED");
        properties.put("hs_task_type", "TODO");
        if (task.body() != null && !task.body().isBlank()) {
            properties.put("hs_task_body", task.body());
        }
        if (task.priority() != null) {
            properties.put("hs_task_priority", task.priority().name());
        }
        if (task.dueAt() != null) {
            properties.put("hs_timestamp", task.dueAt().toEpochMilli());
        }
        if (task.ownerId() != null && !task.ownerId().isBlank()) {
            properties.put("hubspot_owner_id", task.ownerId());
        }
        int typeId = associatedType == CrmObjectType.CONTACT ? TASK_TO_CONTACT : TASK_TO_COMPANY;
        Map<String, Object> association = Map.of(
                "to", Map.of("id", associatedObjectId),
                "types", List.of(Map.of("associationCategory", "HUBSPOT_DEFINED", "associationTypeId", typeId)));
        client.post()
                .uri("/crm/v3/objects/tasks")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("properties", properties, "associations", List.of(association)))
                .retrieve()
                .toBodilessEntity();
    }

    private void ensureProperty(String objectType, String groupName) {
        Map<String, Object> body = Map.of(
                "name", config.summaryPropertyName(),
                "label", "Lolae Summary",
                "type", "string",
                "fieldType", "textarea",
                "groupName", groupName,
                "description", "AI-maintained summary of the latest sales conversations, written by Lolae.");
        try {
            client.post()
                    .uri("/crm/v3/properties/{obj}", objectType)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException e) {
            // 409 = the property already exists, which is exactly the state we want.
            if (e.getStatusCode().value() != 409) {
                throw e;
            }
        }
    }

    private Optional<JsonNode> search(String objectType, String property, String value, List<String> props) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        Map<String, Object> filter = Map.of("propertyName", property, "operator", "EQ", "value", value);
        Map<String, Object> body = Map.of(
                "filterGroups", List.of(Map.of("filters", List.of(filter))),
                "properties", requestedProps(props),
                "limit", 1);
        JsonNode response = client.post()
                .uri("/crm/v3/objects/{obj}/search", objectType)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(JsonNode.class);
        if (response == null) {
            return Optional.empty();
        }
        JsonNode results = response.path("results");
        return results.isArray() && !results.isEmpty() ? Optional.of(results.get(0)) : Optional.empty();
    }

    private CrmObject contact(JsonNode node) {
        Map<String, String> props = properties(node, CONTACT_PROPS);
        String name = (orEmpty(props.get("firstname")) + " " + orEmpty(props.get("lastname"))).trim();
        String label = !name.isBlank() ? name : orEmpty(props.getOrDefault("email", node.path("id").asString("")));
        return new CrmObject(CrmObjectType.CONTACT, node.path("id").asString(null), label, props);
    }

    private CrmObject company(JsonNode node) {
        Map<String, String> props = properties(node, COMPANY_PROPS);
        String label = props.get("name") != null ? props.get("name")
                : orEmpty(props.getOrDefault("domain", node.path("id").asString("")));
        return new CrmObject(CrmObjectType.COMPANY, node.path("id").asString(null), label, props);
    }

    /** Read the requested properties plus the summary property off a HubSpot object's {@code properties} node. */
    private Map<String, String> properties(JsonNode node, List<String> base) {
        JsonNode properties = node.path("properties");
        Map<String, String> values = new LinkedHashMap<>();
        for (String name : requestedProps(base)) {
            String value = properties.path(name).asString(null);
            if (value != null && !value.isBlank()) {
                values.put(name, value);
            }
        }
        return values;
    }

    private List<String> requestedProps(List<String> base) {
        List<String> props = new ArrayList<>(base);
        if (!props.contains(config.summaryPropertyName())) {
            props.add(config.summaryPropertyName());
        }
        return props;
    }

    private String objectPath(CrmObjectType type) {
        return type == CrmObjectType.CONTACT ? "contacts" : "companies";
    }

    private String orEmpty(String value) {
        return value == null ? "" : value;
    }

    private void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("HubSpot connection is missing its " + name);
        }
    }
}
