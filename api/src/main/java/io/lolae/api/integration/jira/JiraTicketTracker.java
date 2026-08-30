package io.lolae.api.integration.jira;

import io.lolae.api.backlog.TicketTracker;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Jira Cloud adapter for the {@link TicketTracker} port (FR-5.1), REST v3 over {@link RestClient} with
 * Basic auth (email + API token). All Jira/JQL/ADF specifics stay inside this package (DC-2); the Backlog
 * agent sees only the port. Constructed per tenant by {@link TenantTicketTrackers} from that tenant's
 * connection, so each customer's tickets are filed into their own Jira; tests and log runs never build one.
 */
public class JiraTicketTracker implements TicketTracker {

    private final JiraConfig config;
    private final RestClient client;

    public JiraTicketTracker(JiraConfig config) {
        requireConfigured(config);
        this.config = config;
        String basic = Base64.getEncoder().encodeToString(
                (config.email() + ":" + config.apiToken()).getBytes(StandardCharsets.UTF_8));
        this.client = RestClient.builder()
                .baseUrl(config.baseUrl())
                .defaultHeader("Authorization", "Basic " + basic)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Override
    public List<Ticket> search(TicketQuery query) {
        JsonNode response = client.post()
                .uri("/rest/api/3/search/jql")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("jql", jql(query), "maxResults", 10, "fields", List.of("summary", "description")))
                .retrieve()
                .body(JsonNode.class);

        List<Ticket> tickets = new ArrayList<>();
        if (response != null) {
            for (JsonNode issue : response.path("issues")) {
                String key = issue.path("key").asString("");
                JsonNode fields = issue.path("fields");
                tickets.add(new Ticket(key, fields.path("summary").asString(""),
                        flatten(fields.path("description")), browseUrl(key)));
            }
        }
        return tickets;
    }

    @Override
    public TicketRef create(TicketRequest request) {
        String issueType = request.issueType() == null || request.issueType().isBlank()
                ? config.defaultIssueType() : request.issueType();
        Map<String, Object> fields = Map.of(
                "project", Map.of("key", config.projectKey()),
                "summary", request.title(),
                "issuetype", Map.of("name", issueType),
                "labels", request.labels(),
                "description", adf(request.description()));
        JsonNode response = client.post()
                .uri("/rest/api/3/issue")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("fields", fields))
                .retrieve()
                .body(JsonNode.class);
        String key = response == null ? null : response.path("key").asString(null);
        if (key == null) {
            throw new LolaeException("Jira create returned no key");
        }
        return new TicketRef(key, browseUrl(key));
    }

    @Override
    public void comment(String ticketKey, String comment) {
        client.post()
                .uri("/rest/api/3/issue/{key}/comment", ticketKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("body", adf(comment)))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void addLabels(String ticketKey, List<String> labels) {
        List<Map<String, Object>> ops = labels.stream()
                .map(label -> Map.<String, Object>of("add", label))
                .toList();
        client.put()
                .uri("/rest/api/3/issue/{key}", ticketKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("update", Map.of("labels", ops)))
                .retrieve()
                .toBodilessEntity();
    }

    private String jql(TicketQuery query) {
        StringBuilder jql = new StringBuilder("project = ").append(quote(config.projectKey()));
        if (query.labels() != null && !query.labels().isEmpty()) {
            String labels = query.labels().stream().map(this::quote).reduce((a, b) -> a + ", " + b).orElse("");
            jql.append(" AND labels IN (").append(labels).append(")");
        }
        if (query.keywords() != null && !query.keywords().isEmpty()) {
            String text = String.join(" ", query.keywords()).replace("\"", " ");
            jql.append(" AND text ~ ").append(quote(text));
        }
        jql.append(" ORDER BY created DESC");
        return jql.toString();
    }

    /** Atlassian Document Format doc: one paragraph per non-blank line (plain text is enough for FR-5.1). */
    private Map<String, Object> adf(String text) {
        List<Map<String, Object>> paragraphs = new ArrayList<>();
        for (String line : (text == null ? "" : text).split("\n")) {
            String trimmed = line.strip();
            if (!trimmed.isEmpty()) {
                paragraphs.add(Map.of("type", "paragraph",
                        "content", List.of(Map.of("type", "text", "text", trimmed))));
            }
        }
        if (paragraphs.isEmpty()) {
            paragraphs.add(Map.of("type", "paragraph",
                    "content", List.of(Map.of("type", "text", "text", "—"))));
        }
        return Map.of("type", "doc", "version", 1, "content", paragraphs);
    }

    private String flatten(JsonNode node) {
        if (node == null || node.isNull()) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        collectText(node, text);
        return text.toString().strip();
    }

    private void collectText(JsonNode node, StringBuilder out) {
        if (node.has("text")) {
            out.append(node.path("text").asString("")).append(' ');
        }
        for (JsonNode child : node.path("content")) {
            collectText(child, out);
        }
    }

    private String browseUrl(String key) {
        return config.baseUrl().replaceAll("/+$", "") + "/browse/" + key;
    }

    private String quote(String value) {
        return "\"" + value.replace("\"", "") + "\"";
    }

    private void requireConfigured(JiraConfig config) {
        require(config.baseUrl(), "base URL");
        require(config.email(), "email");
        require(config.apiToken(), "API token");
        require(config.projectKey(), "project key");
    }

    private void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Jira connection is missing its " + name);
        }
    }
}
