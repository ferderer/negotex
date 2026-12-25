package dev.negotex.persistence;

import dev.negotex.envelope.Envelope;
import dev.negotex.error.HandlerError;
import dev.negotex.error.NegotexHandlerException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

@EnabledIfEnvironmentVariable(named = "NEGOTEX_TEST_TIMESCALE_JDBC_URL", matches = ".+")
class TimescaleEnvelopeEventWriterTest {

    @Test
    void initializesHypertablesAndPersistsAllThreeEventTypes() throws Exception {
        var dataSource = new PGSimpleDataSource();
        dataSource.setURL(System.getenv("NEGOTEX_TEST_TIMESCALE_JDBC_URL"));
        var jdbc = new JdbcTemplate(dataSource);
        String schema = "audit_test_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE SCHEMA " + schema);
        try {
            dataSource.setCurrentSchema(schema + ",public");
            jdbc.execute(new ClassPathResource("db/audit-event-schema.sql")
                    .getContentAsString(StandardCharsets.UTF_8));

            var writer = new TimescaleEnvelopeEventWriter(dataSource);
            var envelope = new Envelope("envelope", "instance", "process", "1.0.0", "hash",
                    Instant.EPOCH, Instant.EPOCH, Map.of());
            writer.write(new EnvelopeEvent.Completion(envelope, "start", "v1", List.of("next"), 1));
            writer.write(new EnvelopeEvent.Failure(envelope, "work", "v1",
                    new NegotexHandlerException(HandlerError.PAYLOAD_ATTRIBUTE_MISSING), 0, 0, "DLQ"));
            writer.write(new EnvelopeEvent.Termination(envelope, "end", "v1", 1));

            assertEquals(3L, jdbc.queryForObject("""
                    SELECT count(*) FROM timescaledb_information.hypertables WHERE hypertable_schema = ?
                    """, Long.class, schema));
            assertEquals("hash", jdbc.queryForObject("SELECT envelope_hash FROM node_completions", String.class));
            assertEquals("hash", jdbc.queryForObject("SELECT envelope_hash FROM node_failures", String.class));
            assertEquals("payload-attribute-missing",
                    jdbc.queryForObject("SELECT error_type FROM node_failures", String.class));
            assertEquals("hash", jdbc.queryForObject("SELECT envelope_hash FROM process_terminations", String.class));
        } finally {
            jdbc.execute("DROP SCHEMA " + schema + " CASCADE");
        }
    }
}
