package com.dsapractice.reconciliation.provider;

import com.dsapractice.reconciliation.config.ReconciliationProperties;
import com.dsapractice.reconciliation.core.DiscrepancyClassifier;
import com.dsapractice.reconciliation.model.Classification;
import com.dsapractice.reconciliation.model.ClassificationResult;
import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(name = "reconciliation.provider", havingValue = "anthropic")
public class AnthropicClassifier implements DiscrepancyClassifier {
    private final ReconciliationProperties properties;
    private final ObjectMapper mapper = new ObjectMapper();
    private final RestClient client = RestClient.builder()
            .baseUrl("https://api.anthropic.com")
            .build();

    public AnthropicClassifier(ReconciliationProperties properties) {
        this.properties = properties;
    }

    @Override
    public ClassificationResult classify(GatewayRecord gateway, LedgerRecord ledger) {
        if (properties.anthropic().apiKey().isBlank()) {
            throw new IllegalStateException("ANTHROPIC_API_KEY is required for the anthropic provider");
        }
        String prompt = """
                Classify this reconciliation pair. Return JSON only with:
                {"classification":"matched|amount_mismatch|missing_in_ledger|duplicate|timing_difference",
                 "confidence":0.0,"reasoning":"string","evidence":["record IDs"]}
                Gateway: %s
                Ledger: %s
                Rules: cite only the supplied record IDs and never invent evidence.
                """.formatted(gateway, ledger == null ? "null" : ledger);

        String body = mapper.valueToTree(Map.of(
                "model", properties.anthropic().model(),
                "max_tokens", 300,
                "messages", List.of(Map.of("role", "user", "content", prompt))
        )).toString();

        String response = client.post()
                .uri("/v1/messages")
                .header("x-api-key", properties.anthropic().apiKey())
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        try {
            JsonNode root = mapper.readTree(response);
            String jsonText = root.path("content").get(0).path("text").asText();
            JsonNode result = mapper.readTree(jsonText);
            List<String> evidence = new ArrayList<>();
            result.path("evidence").forEach(node -> evidence.add(node.asText()));
            JsonNode usage = root.path("usage");
            return new ClassificationResult(
                    Classification.valueOf(result.path("classification").asText().toUpperCase()),
                    result.path("confidence").asDouble(),
                    result.path("reasoning").asText(),
                    evidence,
                    usage.path("input_tokens").asInt(),
                    usage.path("output_tokens").asInt()
            );
        } catch (Exception exception) {
            throw new IllegalArgumentException("Invalid Anthropic response JSON", exception);
        }
    }
}
