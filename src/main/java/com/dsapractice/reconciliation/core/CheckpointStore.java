package com.dsapractice.reconciliation.core;

import com.dsapractice.reconciliation.config.ReconciliationProperties;
import com.dsapractice.reconciliation.model.AuditResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

@Component
public class CheckpointStore {
    private final ReconciliationProperties properties;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    public CheckpointStore(ReconciliationProperties properties) {
        this.properties = properties;
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.sqlite.JDBC");
        dataSource.setUrl("jdbc:sqlite:" + properties.sqlitePath());
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @PostConstruct
    public void initialize() throws Exception {
        Path parent = Path.of(properties.sqlitePath()).getParent();
        if (parent != null) Files.createDirectories(parent);
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS reconciliation_checkpoints (
                    run_id TEXT NOT NULL,
                    record_id TEXT NOT NULL,
                    status TEXT NOT NULL,
                    audit_json TEXT,
                    PRIMARY KEY (run_id, record_id)
                )
                """);
    }

    public Optional<AuditResult> completed(String runId, String recordId) {
        return jdbc.query(
                "SELECT audit_json FROM reconciliation_checkpoints WHERE run_id=? AND record_id=? AND status='COMPLETED'",
                rs -> rs.next() ? Optional.of(readAudit(rs.getString("audit_json"))) : Optional.empty(),
                runId, recordId
        );
    }

    public void save(String runId, AuditResult audit) throws Exception {
        jdbc.update("""
                INSERT INTO reconciliation_checkpoints(run_id, record_id, status, audit_json)
                VALUES (?, ?, 'COMPLETED', ?)
                ON CONFLICT(run_id, record_id) DO UPDATE SET
                    status='COMPLETED', audit_json=excluded.audit_json
                """, runId, audit.recordId(), mapper.writeValueAsString(audit));
    }

    private AuditResult readAudit(String json) {
        try {
            return mapper.readValue(json, AuditResult.class);
        } catch (Exception exception) {
            throw new IllegalStateException("Invalid checkpoint audit JSON", exception);
        }
    }
}
