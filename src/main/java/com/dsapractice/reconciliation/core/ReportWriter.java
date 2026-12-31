package com.dsapractice.reconciliation.core;

import com.dsapractice.reconciliation.config.ReconciliationProperties;
import com.dsapractice.reconciliation.model.AuditResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class ReportWriter {
    private final ReconciliationProperties properties;
    private final ObjectMapper mapper;

    public ReportWriter(ReconciliationProperties properties) {
        this.properties = properties;
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    public void write(List<AuditResult> results) throws Exception {
        Path out = Path.of(properties.outDir());
        Files.createDirectories(out);
        Files.writeString(out.resolve("audit_trail.json"),
                mapper.writerWithDefaultPrettyPrinter().writeValueAsString(results),
                StandardCharsets.UTF_8);

        StringBuilder csv = new StringBuilder(
                "record_id,classification,confidence,reasoning,evidence,llm_used,tokens_in,tokens_out\n");
        for (AuditResult result : results) {
            csv.append(csv(result.recordId())).append(',')
                    .append(result.classification()).append(',')
                    .append(result.confidence()).append(',')
                    .append(csv(result.reasoning())).append(',')
                    .append(csv(String.join("|", result.evidence()))).append(',')
                    .append(result.llmUsed()).append(',')
                    .append(result.tokensIn()).append(',')
                    .append(result.tokensOut()).append('\n');
        }
        Files.writeString(out.resolve("reconciliation_report.csv"),
                csv.toString(), StandardCharsets.UTF_8);

        Map<String, Long> counts = new java.util.LinkedHashMap<>();
        results.forEach(result -> counts.merge(result.classification().name(), 1L, Long::sum));
        StringBuilder rows = new StringBuilder();
        counts.forEach((name, count) -> rows.append("<tr><td>").append(name)
                .append("</td><td>").append(count).append("</td></tr>\n"));
        int tokens = results.stream().mapToInt(AuditResult::tokensIn).sum()
                + results.stream().mapToInt(AuditResult::tokensOut).sum();
        String html = "<html><body><h1>Reconciliation Summary</h1>"
                + "<p>Records: " + results.size() + " | Total tokens: " + tokens + "</p>"
                + "<table border=\"1\"><tr><th>Classification</th><th>Count</th></tr>"
                + rows + "</table></body></html>";
        Files.writeString(out.resolve("summary.html"), html, StandardCharsets.UTF_8);
    }

    private static String csv(String value) {
        String safe = value == null ? "" : value.replace("\"", "\"\"");
        return "\"" + safe + "\"";
    }
}
