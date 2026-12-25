package dev.negotex.persistence;

import dev.negotex.envelope.Envelope;
import dev.negotex.error.HandlerError;
import dev.negotex.error.NegotexHandlerException;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class H2EnvelopeEventWriterTest {

    @Test
    void failureStoresTheErrorCodeAsErrorType() {
        var dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        var envelope = new Envelope("envelope", "instance", "process", "1.0.0", "hash",
                Instant.EPOCH, Instant.EPOCH, Map.of());

        new H2EnvelopeEventWriter(dataSource).write(new EnvelopeEvent.Failure(envelope, "work", "v1",
                new NegotexHandlerException(HandlerError.PAYLOAD_ATTRIBUTE_MISSING),
                0, 3, "DLQ"));

        assertThat(new JdbcTemplate(dataSource).queryForMap("SELECT error_type, error_message FROM node_failures"))
                .containsEntry("ERROR_TYPE", "payload-attribute-missing")
                .containsEntry("ERROR_MESSAGE", "Required payload attribute is absent");
    }
}
