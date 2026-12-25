package dev.negotex.transport;

import dev.negotex.envelope.Envelope;
import dev.negotex.error.NegotexException;
import dev.negotex.error.NegotexRuntimeError;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Jackson's messages can quote payload values, so a failure carries neither them nor the cause. */
class EnvelopeSerializerTest {

    private final EnvelopeSerializer serializer = new EnvelopeSerializer();

    @Test
    void failedSerialisationCarriesNoCause() {
        var envelope = new Envelope("envelope", "instance", "process", "1.0.0", "hash",
                Instant.EPOCH, Instant.EPOCH, Map.of("secret", new Unserialisable()));

        var e = catchThrowableOfType(NegotexException.class, () -> serializer.serialise(envelope));

        assertThat(e.error()).isEqualTo(NegotexRuntimeError.ENVELOPE_SERIALISATION_FAILED);
        assertThat(e.getCause()).isNull();
        assertThat(e.logContextLine()).isEqualTo(" envelopeId=envelope");
    }

    @Test
    void failedDeserialisationCarriesNoCause() {
        var bytes = "{\"envelopeId\": secret-value".getBytes(StandardCharsets.UTF_8);

        var e = catchThrowableOfType(NegotexException.class, () -> serializer.deserialise(bytes));

        assertThat(e.error()).isEqualTo(NegotexRuntimeError.ENVELOPE_DESERIALISATION_FAILED);
        assertThat(e.getCause()).isNull();
        assertThat(e.logContext()).isEmpty();
    }

    /** A payload value whose getter fails with a message that must not reach the log. */
    static final class Unserialisable {
        public String getValue() {
            throw new IllegalStateException("secret-value");
        }
    }
}
