package io.lolae.api.integration.vertex;

import com.google.adk.models.Gemini;
import com.google.adk.models.LlmRequest;
import com.google.adk.models.LlmResponse;
import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.EmbedContentResponse;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GoogleSearch;
import com.google.genai.types.GroundingChunk;
import com.google.genai.types.GroundingMetadata;
import com.google.genai.types.Part;
import com.google.genai.types.Tool;
import io.lolae.api.ai.LanguageModel;
import io.lolae.api.common.exception.LolaeException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The Vertex Gemini adapter for the {@link LanguageModel} port (D3): the fleet's agents run on Google
 * ADK for Java, which uses the Gen AI SDK as its Gemini transport. Vendor types stay inside this
 * package (DC-2); agents see only the port. Active only when {@code lolae.ai.provider=vertex}, so tests
 * and local canned runs never touch it.
 */
@Component
@ConditionalOnProperty(prefix = "lolae.ai", name = "provider", havingValue = "vertex")
public class VertexGeminiLanguageModel implements LanguageModel {

    private final Client client;
    private final VertexProperties properties;
    private final ObjectMapper objectMapper;

    public VertexGeminiLanguageModel(Client client, VertexProperties properties, ObjectMapper objectMapper) {
        this.client = client;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public <T> T generate(String model, String prompt, Class<T> type) {
        GenerateContentConfig config = GenerateContentConfig.builder()
                .responseMimeType("application/json")
                .build();
        String json = generateText(model, prompt, config);
        try {
            return objectMapper.readValue(json, type);
        } catch (RuntimeException e) {
            throw new LolaeException("Failed to parse Gemini response as " + type.getSimpleName())
                    .set("model", model);
        }
    }

    @Override
    public Grounded generateGrounded(String model, String prompt) {
        // Google Search grounding is mandatory for the Researcher (FR-3.1): the googleSearch tool makes
        // Gemini search the web and return grounding metadata, from which we lift the source URLs (FR-3.2).
        GenerateContentConfig config = GenerateContentConfig.builder()
                .tools(Tool.builder().googleSearch(GoogleSearch.builder().build()).build())
                .build();
        LlmResponse response = generate(model, prompt, config);
        return new Grounded(textOf(response), sourcesOf(response));
    }

    @Override
    public float[] embed(String text) {
        EmbedContentResponse response = client.models.embedContent(properties.embeddingModel(), text, null);
        List<Float> values = response.embeddings()
                .filter(list -> !list.isEmpty())
                .flatMap(list -> list.get(0).values())
                .orElse(List.of());
        float[] vector = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            vector[i] = values.get(i);
        }
        return vector;
    }

    private String generateText(String model, String prompt, GenerateContentConfig config) {
        return textOf(generate(model, prompt, config));
    }

    private LlmResponse generate(String model, String prompt, GenerateContentConfig config) {
        Gemini gemini = new Gemini(model, client);
        LlmRequest request = LlmRequest.builder()
                .model(model)
                .contents(List.of(Content.fromParts(Part.fromText(prompt))))
                .config(config)
                .build();
        return gemini.generateContent(request, false).blockingLast();
    }

    /** Source URLs from the grounding metadata (FR-3.2), de-duplicated in first-seen order. */
    private List<String> sourcesOf(LlmResponse response) {
        Set<String> urls = new LinkedHashSet<>();
        response.groundingMetadata()
                .flatMap(GroundingMetadata::groundingChunks)
                .ifPresent(chunks -> {
                    for (GroundingChunk chunk : chunks) {
                        chunk.web().flatMap(web -> web.uri())
                                .filter(uri -> !uri.isBlank())
                                .ifPresent(urls::add);
                    }
                });
        return new ArrayList<>(urls);
    }

    private String textOf(LlmResponse response) {
        return response.content()
                .flatMap(Content::parts)
                .map(parts -> {
                    StringBuilder text = new StringBuilder();
                    for (Part part : parts) {
                        part.text().ifPresent(text::append);
                    }
                    return text.toString();
                })
                .orElse("");
    }
}
