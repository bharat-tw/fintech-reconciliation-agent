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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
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
        LinkedHashSet<String> evidenceIds = new LinkedHashSet<>();
        if (gateway.txnId() != null && !gateway.txnId().isBlank()) {
            evidenceIds.add(gateway.txnId());
        }
        if (ledger != null && ledger.ledgerId() != null && !ledger.ledgerId().isBlank()) {
            evidenceIds.add(ledger.ledgerId());
        }
        List<String> allowedEvidence = List.copyOf(evidenceIds);
        if (allowedEvidence.isEmpty()) {
            throw new IllegalArgumentException("Cannot classify a pair without evidence record IDs");
        }
        String prompt = """
                Classify this reconciliation pair. Return JSON only with:
                {"classification":"matched|amount_mismatch|missing_in_ledger|duplicate|timing_difference",
                 "confidence":0.0,"reasoning":"string","evidence":["record IDs"]}
                Gateway: %s
                Ledger: %s
                Allowed evidence IDs: %s
                Rules: evidence must contain only exact strings from Allowed evidence IDs.
                Do not prefix IDs with field names or include order references as evidence.
                """.formatted(gateway, ledger == null ? "null" : ledger, allowedEvidence);

        Map<String, Object> outputSchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "classification", Map.of(
                                "type", "string",
                                "enum", List.of("matched", "amount_mismatch", "missing_in_ledger",
                                        "duplicate", "timing_difference")),
                        "confidence", Map.of("type", "number"),
                        "reasoning", Map.of("type", "string"),
                        "evidence", Map.of("type", "array",
                                "items", Map.of("type", "string", "enum", allowedEvidence))
                ),
                "required", List.of("classification", "confidence", "reasoning", "evidence"),
                "additionalProperties", false
        );
        String body = mapper.valueToTree(Map.of(
                "model", properties.anthropic().model(),
                "max_tokens", 300,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "output_config", Map.of(
                        "format", Map.of(
                                "type", "json_schema",
                                "schema", outputSchema
                        )
                )
        )).toString();

        var request = client.post()
                .uri("/v1/messages")
                .header("x-api-key", properties.anthropic().apiKey())
                .header("anthropic-version", "2023-06-01")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body);
        if (!properties.anthropic().workspaceId().isBlank()) {
            request.header("anthropic-workspace-id", properties.anthropic().workspaceId());
        }
        String response = request.retrieve().body(String.class);
        return parseResponse(response);
    }

    ClassificationResult parseResponse(String response) {
        try {
            JsonNode root = mapper.readTree(response);
            JsonNode textBlock = null;
            for (JsonNode block : root.path("content")) {
                if ("text".equals(block.path("type").asText()) && block.path("text").isTextual()) {
                    textBlock = block.path("text");
                    break;
                }
            }
            if (textBlock == null) {
                throw new IllegalArgumentException("Anthropic response did not contain a text block");
            }
            String jsonText = textBlock.asText();
            JsonNode result = mapper.readTree(jsonText);
            JsonNode classificationNode = result.get("classification");
            if (classificationNode == null || !classificationNode.isTextual()
                    || classificationNode.asText().isBlank()) {
                throw new IllegalArgumentException("Anthropic response is missing classification");
            }
            Classification classification;
            try {
                classification = Classification.valueOf(
                        classificationNode.asText().trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new IllegalArgumentException("Anthropic response has an unsupported classification",
                        exception);
            }
            JsonNode confidence = result.get("confidence");
            if (confidence == null || !confidence.isNumber()
                    || confidence.doubleValue() < 0 || confidence.doubleValue() > 1) {
                throw new IllegalArgumentException("Anthropic response has an invalid confidence");
            }
            JsonNode reasoning = result.get("reasoning");
            if (reasoning == null || !reasoning.isTextual()) {
                throw new IllegalArgumentException("Anthropic response is missing reasoning");
            }
            JsonNode evidenceNode = result.get("evidence");
            if (evidenceNode == null || !evidenceNode.isArray()) {
                throw new IllegalArgumentException("Anthropic response is missing evidence");
            }
            List<String> evidence = new ArrayList<>();
            for (JsonNode item : evidenceNode) {
                if (!item.isTextual()) {
                    throw new IllegalArgumentException("Anthropic response contains invalid evidence");
                }
                evidence.add(item.asText());
            }
            JsonNode usage = root.path("usage");
            return new ClassificationResult(
                    classification,
                    confidence.doubleValue(),
                    reasoning.asText(),
                    evidence,
                    usage.path("input_tokens").asInt(),
                    usage.path("output_tokens").asInt()
            );
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new IllegalArgumentException("Anthropic response did not contain valid structured JSON",
                    exception);
        }
    }
}
