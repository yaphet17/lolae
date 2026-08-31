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
