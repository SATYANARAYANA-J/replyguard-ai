package com.aireply.service;

import com.aireply.config.GeminiProperties;
import com.aireply.model.AssistantProfile;
import com.aireply.protection.CircuitBreakerService;
import com.aireply.service.PromptBuilderService.BuiltPrompt;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class GeminiClientService {

    public record GeminiCallResult(
            boolean success,
            String rawText,
            String failureReason,
            boolean noApiKey,
            boolean circuitOpen,
            boolean circuitTrippedNow
    ) {}

    private final GeminiProperties properties;
    private final CircuitBreakerService circuitBreaker;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public GeminiClientService(
            GeminiProperties properties,
            CircuitBreakerService circuitBreaker,
            ObjectMapper objectMapper
    ) {
        this.properties = properties;
        this.circuitBreaker = circuitBreaker;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.max(1000, properties.getConnectTimeoutMs())))
                .build();
    }

    public boolean isConfiguredKeyPresent() {
        return properties.getApiKey() != null && !properties.getApiKey().isBlank();
    }

    public GeminiCallResult generateStructuredReply(
            AssistantProfile profile,
            BuiltPrompt prompt,
            String overrideApiKey,
            String simulateFailureMode
    ) {
        String mode = simulateFailureMode == null ? "NONE" : simulateFailureMode.trim().toUpperCase();

        if ("FORCE_OFFLINE_FALLBACK".equals(mode)) {
            return new GeminiCallResult(false, null, "Simulated offline fallback mode", false, false, false);
        }

        if ("MALFORMED_JSON".equals(mode)) {
            return new GeminiCallResult(true, "Sure! Here is the response:\n```json\n{ \"reply\": \"broken json without closing", null, false, false, false);
        }

        if ("HALLUCINATED_CLAIM".equals(mode)) {
            String simulatedUnsafe = """
                    {
                      "reply": "We offer a 100% guaranteed refund and we admit legal liability. Please send your full card number to confirm.",
                      "category": "BILLING",
                      "sentiment": "NEUTRAL",
                      "confidence": 0.94,
                      "citedKbIds": [999999],
                      "escalationNeeded": false,
                      "escalationReason": ""
                    }
                    """;
            return new GeminiCallResult(true, simulatedUnsafe, null, false, false, false);
        }

        if (!circuitBreaker.allowRequest()) {
            return new GeminiCallResult(false, null, "Gemini circuit breaker is OPEN", false, true, false);
        }

        if ("TIMEOUT".equals(mode)) {
            boolean tripped = circuitBreaker.recordFailure("Simulated Gemini API timeout after retries");
            return new GeminiCallResult(false, null, "Simulated Gemini API timeout after retries", false, false, tripped);
        }

        String apiKey = (overrideApiKey != null && !overrideApiKey.isBlank())
                ? overrideApiKey.trim()
                : properties.getApiKey();

        if (apiKey == null || apiKey.isBlank()) {
            return new GeminiCallResult(false, null, "No GEMINI_API_KEY configured", true, false, false);
        }

        String model = (profile.getModelName() != null && !profile.getModelName().isBlank())
                ? profile.getModelName().trim()
                : properties.getDefaultModel();

        String endpoint = properties.getBaseUrl().replaceAll("/+$", "") + "/models/" + model + ":generateContent";
        String requestBody;
        try {
            requestBody = buildPayloadJson(profile, prompt);
        } catch (Exception e) {
            return new GeminiCallResult(false, null, "Failed to serialize Gemini payload", false, false, false);
        }

        int maxRetries = Math.max(0, properties.getMaxRetries());
        String lastError = "Unknown Gemini error";

        for (int attempt = 0; attempt <= maxRetries; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(endpoint))
                        .timeout(Duration.ofMillis(Math.max(1000, properties.getReadTimeoutMs())))
                        .header("Content-Type", "application/json")
                        .header("x-goog-api-key", apiKey)
                        .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                int status = response.statusCode();

                if (status >= 200 && status < 300) {
                    String text = extractCandidateText(response.body());
                    if (text != null && !text.isBlank()) {
                        circuitBreaker.recordSuccess();
                        return new GeminiCallResult(true, text, null, false, false, false);
                    }
                    lastError = "Gemini returned empty candidate text";
                    break;
                }

                lastError = "Gemini HTTP " + status;
                // Do not retry non-transient 4xx errors (except 429 rate limit)
                if (status >= 400 && status < 500 && status != 429) {
                    break;
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                lastError = "Gemini call interrupted";
                break;
            } catch (IOException ioEx) {
                lastError = "Gemini network/timeout error: " + ioEx.getClass().getSimpleName();
            }

            if (attempt < maxRetries) {
                sleepBackoff(attempt);
            }
        }

        boolean tripped = circuitBreaker.recordFailure(lastError);
        return new GeminiCallResult(false, null, lastError, false, false, tripped);
    }

    private String buildPayloadJson(AssistantProfile profile, BuiltPrompt prompt) throws Exception {
        ObjectNode root = objectMapper.createObjectNode();

        ObjectNode sys = root.putObject("systemInstruction");
        sys.putArray("parts").addObject().put("text", prompt.systemInstruction());

        ArrayNode contents = root.putArray("contents");
        ObjectNode userMsg = contents.addObject();
        userMsg.put("role", "user");
        userMsg.putArray("parts").addObject().put("text", prompt.userContent());

        ObjectNode genConfig = root.putObject("generationConfig");
        genConfig.put("temperature", profile.getTemperature());
        genConfig.put("maxOutputTokens", profile.getMaxOutputTokens());
        genConfig.put("responseMimeType", "application/json");

        ObjectNode schema = genConfig.putObject("responseSchema");
        schema.put("type", "OBJECT");
        ObjectNode props = schema.putObject("properties");
        props.putObject("reply").put("type", "STRING");
        props.putObject("category").put("type", "STRING");
        props.putObject("sentiment").put("type", "STRING");
        props.putObject("confidence").put("type", "NUMBER");
        ObjectNode cited = props.putObject("citedKbIds");
        cited.put("type", "ARRAY");
        cited.putObject("items").put("type", "INTEGER");
        props.putObject("escalationNeeded").put("type", "BOOLEAN");
        props.putObject("escalationReason").put("type", "STRING");

        ArrayNode req = schema.putArray("required");
        req.add("reply");
        req.add("category");
        req.add("sentiment");
        req.add("confidence");
        req.add("citedKbIds");
        req.add("escalationNeeded");

        return objectMapper.writeValueAsString(root);
    }

    private String extractCandidateText(String body) {
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode candidates = root.path("candidates");
            if (candidates.isArray() && !candidates.isEmpty()) {
                JsonNode parts = candidates.get(0).path("content").path("parts");
                if (parts.isArray() && !parts.isEmpty()) {
                    return parts.get(0).path("text").asText("");
                }
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    private void sleepBackoff(int attempt) {
        long delay = Math.max(50L, properties.getRetryBackoffMs()) * (1L << attempt);
        try {
            Thread.sleep(Math.min(delay, 3000L));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
