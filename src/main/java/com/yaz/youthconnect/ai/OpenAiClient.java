package com.yaz.youthconnect.ai;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Minimal OpenAI Chat Completions client (POST /v1/chat/completions),
 * used instead of the Python "openai" SDK.
 */
@Component
public class OpenAiClient {

    private final String apiKey;
    private final String model;
    private final String baseUrl;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    public OpenAiClient(@Value("${app.openai.api-key}") String apiKey,
                        @Value("${app.openai.model:gpt-3.5-turbo}") String model,
                        @Value("${app.openai.base-url:https://api.openai.com/v1}") String baseUrl,
                        ObjectMapper json) {
        this.apiKey = apiKey;
        this.model = model;
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.json = json;
    }

    /** Same check as the Django services' __init__. */
    public void requireKey() {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("OPENAI_API_KEY not found in settings");
        }
    }

    public record Completion(String content, int totalTokens) {
    }

    public Completion complete(List<Map<String, String>> messages, int maxTokens, double temperature) {
        requireKey();
        try {
            HttpResponse<String> response = http.send(request(messages, maxTokens, temperature, false),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JsonNode body = json.readTree(response.body());
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("OpenAI error " + response.statusCode() + ": "
                        + body.path("error").path("message").asString(response.body()));
            }
            String content = body.path("choices").path(0).path("message").path("content").asString("");
            int tokens = body.path("usage").path("total_tokens").asInt(0);
            return new Completion(content, tokens);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling OpenAI", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    /**
     * Streams the completion; {@code onDelta} receives each content piece.
     *
     * @return total tokens if the API reported usage, else 0
     */
    public int stream(List<Map<String, String>> messages, int maxTokens, double temperature,
                      Consumer<String> onDelta) {
        requireKey();
        try {
            HttpResponse<InputStream> response = http.send(request(messages, maxTokens, temperature, true),
                    HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() >= 400) {
                String err = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
                throw new IllegalStateException("OpenAI error " + response.statusCode() + ": " + err);
            }
            int tokens = 0;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if (data.equals("[DONE]")) {
                        break;
                    }
                    JsonNode chunk = json.readTree(data);
                    JsonNode content = chunk.path("choices").path(0).path("delta").path("content");
                    if (content.isString()) {
                        onDelta.accept(content.asString());
                    }
                    if (chunk.path("usage").isObject()) {
                        tokens = chunk.path("usage").path("total_tokens").asInt(tokens);
                    }
                }
            }
            return tokens;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while calling OpenAI", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    private HttpRequest request(List<Map<String, String>> messages, int maxTokens, double temperature,
                                boolean stream) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("messages", messages);
        payload.put("max_tokens", maxTokens);
        payload.put("temperature", temperature);
        payload.put("stream", stream);
        return HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                .timeout(Duration.ofSeconds(120))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload), StandardCharsets.UTF_8))
                .build();
    }
}
