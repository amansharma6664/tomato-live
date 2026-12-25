package com.tomato.live.support;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Function;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Tool-calling loop for any OpenAI-compatible API (Groq by default). Returns empty when no key is set or the call fails. */
@Component
class LlmClient {
    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private static final String SYSTEM = "You are Tomato's order support. Always call the tools before answering. "
            + "State only facts returned by the tools and never guess a status, time or reason. Reply briefly in "
            + "the customer's language. Write the status exactly as the tool returns it.";

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json;
    private final String key;
    private final String baseUrl;
    private final String model;

    LlmClient(ObjectMapper json, @Value("${LLM_API_KEY:}") String key,
              @Value("${LLM_BASE_URL:https://api.groq.com/openai/v1}") String baseUrl,
              @Value("${LLM_MODEL:openai/gpt-oss-20b}") String model) {
        this.json = json;
        this.key = key;
        this.baseUrl = baseUrl;
        this.model = model;
    }

    Optional<String> ask(String question, Function<String, Object> tool, Set<String> used) {
        if (key.isBlank()) return Optional.empty();
        var tools = List.of(tool("get_order_status", "Current status, payment, rider and total of the order"),
                tool("get_delay_reason", "Whether the order is delayed and why"));
        List<Object> messages = new ArrayList<>(List.of(
                Map.of("role", "system", "content", SYSTEM),
                Map.of("role", "user", "content", question)));
        try {
            for (int turn = 0; turn < 4; turn++) {
                var body = Map.of("model", model, "max_completion_tokens", 1000,
                        "tools", tools, "messages", messages);
                var request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                        .timeout(Duration.ofSeconds(20))
                        .header("authorization", "Bearer " + key)
                        .header("content-type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build();
                var response = http.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    log.warn("LLM call failed: {}", response.statusCode());
                    return Optional.empty();
                }
                JsonNode reply = json.readTree(response.body()).path("choices").path(0).path("message");
                JsonNode calls = reply.path("tool_calls");
                if (calls.isEmpty()) {
                    return Optional.of(reply.path("content").asText("")).filter(t -> !t.isBlank());
                }
                messages.add(Map.of("role", "assistant", "tool_calls", calls));
                for (JsonNode call : calls) {
                    String name = call.path("function").path("name").asText();
                    used.add(name);
                    messages.add(Map.of("role", "tool", "tool_call_id", call.path("id").asText(),
                            "content", json.writeValueAsString(tool.apply(name))));
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("LLM unavailable: {}", e.toString());
        }
        return Optional.empty();
    }

    private static Map<String, Object> tool(String name, String description) {
        return Map.of("type", "function", "function", Map.of("name", name, "description", description,
                "parameters", Map.of("type", "object", "properties", Map.of())));
    }
}
