package dev.negotex.runtime.processor;

import dev.negotex.envelope.Envelope;
import dev.negotex.error.HandlerError;
import dev.negotex.error.NegotexError;
import dev.negotex.handler.ChoiceHandler;
import dev.negotex.handler.TaskHandler;
import dev.negotex.manifest.EdgeManifest;
import dev.negotex.manifest.MergeStrategy;
import dev.negotex.payload.PayloadExtractor;
import dev.negotex.payload.PayloadInserter;
import dev.negotex.persistence.EnvelopeEvent;
import dev.negotex.publisher.Publisher;
import dev.negotex.runtime.payload.JacksonPayloadConversions;
import dev.negotex.state.InMemoryCorrelationStore;
import dev.negotex.transport.DeliveryContext;
import dev.negotex.transport.EnvelopeListener;
import dev.negotex.transport.EnvelopeTransport;
import dev.negotex.transport.ReceivedEnvelope;
import dev.negotex.transport.Subscription;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Each failure a processor raises keeps the retry decision it had before Guard4j 1.0:
 * stateless nodes retry what is retryable, Join never retries.
 */
class ProcessorFailureTest {

    private static final int MAX_RETRIES = 3;

    private final List<EnvelopeEvent> events = new ArrayList<>();
    private final List<Integer> retries = new ArrayList<>();
    private final JacksonPayloadConversions conversions = new JacksonPayloadConversions();

    @Test
    void choiceWithoutDefaultEdgeGoesToDlq() {
        var choice = new ChoiceProcessor(context(List.of(edge("a", false))), (ChoiceHandler) payload -> null);
        choice.onEnvelope(received(envelope(Map.of()), "start-to-decide"));
        assertDeadLetter(HandlerError.CHOICE_NO_DEFAULT_EDGE);
    }

    @Test
    void choiceWithUnknownEdgeGoesToDlq() {
        var choice = new ChoiceProcessor(context(List.of(edge("a", true))), (ChoiceHandler) payload -> "decide-to-b");
        choice.onEnvelope(received(envelope(Map.of()), "start-to-decide"));
        assertDeadLetter(HandlerError.CHOICE_UNKNOWN_EDGE);
    }

    @Test
    void missingPayloadAttributeGoesToDlq() {
        map(payload -> conversions.convert(payload.get("amount"), Integer.class, "amount"), (out, p) -> p)
                .onEnvelope(received(envelope(Map.of()), "start-to-work"));
        assertDeadLetter(HandlerError.PAYLOAD_ATTRIBUTE_MISSING);
    }

    @Test
    void unconvertiblePayloadAttributeGoesToDlqWithoutCause() {
        map(payload -> conversions.convert(payload.get("amount"), Integer.class, "amount"), (out, p) -> p)
                .onEnvelope(received(envelope(Map.of("amount", "secret-value")), "start-to-work"));
        assertDeadLetter(HandlerError.PAYLOAD_EXTRACTION_FAILED);
        var error = ((EnvelopeEvent.Failure) events.getFirst()).error();
        assertThat(error.getCause()).isNull();
        assertThat(error.logContextLine()).doesNotContain("secret-value");
    }

    @Test
    void reservedPayloadKeyGoesToDlq() {
        map(payload -> payload, (out, p) -> conversions.insert("_internal", 1, p))
                .onEnvelope(received(envelope(Map.of()), "start-to-work"));
        assertDeadLetter(HandlerError.PAYLOAD_KEY_RESERVED);
    }

    @Test
    void existingPayloadAttributeGoesToDlq() {
        map(payload -> payload, (out, p) -> conversions.insert("amount", 2, p))
                .onEnvelope(received(envelope(Map.of("amount", 1)), "start-to-work"));
        assertDeadLetter(HandlerError.PAYLOAD_ATTRIBUTE_EXISTS);
    }

    @Test
    void unexpectedExceptionRetriesUntilExhausted() {
        TaskHandler<Object, Object> failing = input -> { throw new IllegalStateException("bug"); };
        var map = MapProcessor.create(context(List.of()), failing, payload -> payload, (out, p) -> p);

        map.onEnvelope(received(envelope(Map.of()), "start-to-work"));
        map.onEnvelope(new ReceivedEnvelope(envelope(Map.of()),
                new DeliveryContext("start-to-work", "topic", MAX_RETRIES)));

        assertThat(events).extracting(e -> ((EnvelopeEvent.Failure) e).outcome()).containsExactly("RETRYING", "DLQ");
        assertThat(((EnvelopeEvent.Failure) events.getFirst()).error().error()).isEqualTo(HandlerError.UNEXPECTED_FAILURE);
        assertThat(retries).containsExactly(1);
    }

    @Test
    void joinWithoutIncomingEdgeGoesToDlq() {
        join(MergeStrategy.ATTRIBUTE_MERGE).onEnvelope(received(envelope(Map.of()), null));
        assertDeadLetter(HandlerError.JOIN_INCOMING_EDGE_MISSING);
    }

    @Test
    void joinWithDifferentBaseHashesGoesToDlq() {
        joinBranches(MergeStrategy.ATTRIBUTE_MERGE, Map.of("_hash", "x"), Map.of("_hash", "y"));
        assertDeadLetter(HandlerError.JOIN_BASE_HASH_MISMATCH);
    }

    @Test
    void joinWithConflictingAttributeGoesToDlq() {
        joinBranches(MergeStrategy.ATTRIBUTE_MERGE, Map.of("_hash", "x", "k", 1), Map.of("_hash", "x", "k", 2));
        assertDeadLetter(HandlerError.JOIN_ATTRIBUTE_CONFLICT);
    }

    @Test
    void joinWithDeepMergeConflictGoesToDlq() {
        joinBranches(MergeStrategy.DEEP_MERGE, Map.of("_hash", "x", "k", 1), Map.of("_hash", "x", "k", 2));
        assertDeadLetter(HandlerError.JOIN_DEEP_MERGE_CONFLICT);
    }

    private void assertDeadLetter(NegotexError error) {
        assertThat(events).singleElement().isInstanceOfSatisfying(EnvelopeEvent.Failure.class, failure -> {
            assertThat(failure.error().error()).isEqualTo(error);
            assertThat(failure.outcome()).isEqualTo("DLQ");
        });
        assertThat(retries).isEmpty();
    }

    private NodeProcessor map(PayloadExtractor<Object> extractor, PayloadInserter<Object> inserter) {
        TaskHandler<Object, Object> identity = input -> Map.of();
        return MapProcessor.create(context(List.of()), identity, extractor, inserter);
    }

    private JoinProcessor join(MergeStrategy strategy) {
        return new JoinProcessor(context(List.of()), 2, strategy, new InMemoryCorrelationStore(),
                Set.of("a-to-join", "b-to-join"));
    }

    private void joinBranches(MergeStrategy strategy, Map<String, Object> a, Map<String, Object> b) {
        var join = join(strategy);
        join.onEnvelope(received(envelope(a), "a-to-join"));
        join.onEnvelope(received(envelope(b), "b-to-join"));
    }

    private ProcessorContext context(List<EdgeManifest> outgoing) {
        Publisher publisher = new Publisher() {
            @Override public void publish(EnvelopeEvent event) { events.add(event); }
            @Override public void commit() { }
        };
        EnvelopeTransport transport = new EnvelopeTransport() {
            @Override public void send(Envelope envelope, String topic) { }
            @Override public void sendRetry(Envelope envelope, String topic, int retryCount) { retries.add(retryCount); }
            @Override public Subscription subscribe(String topic, String group, EnvelopeListener listener) {
                throw new UnsupportedOperationException();
            }
            @Override public void commit() { }
        };
        return new ProcessorContext("node", "v1", outgoing, publisher, transport, MAX_RETRIES);
    }

    private static EdgeManifest edge(String target, boolean defaultEdge) {
        return new EdgeManifest("decide-to-" + target, "decide", target, "topic-" + target, null, defaultEdge);
    }

    private static Envelope envelope(Map<String, Object> payload) {
        return new Envelope("envelope", "instance", "process", "1.0.0", "hash", Instant.EPOCH, Instant.EPOCH, payload);
    }

    private static ReceivedEnvelope received(Envelope envelope, String edge) {
        return new ReceivedEnvelope(envelope, new DeliveryContext(edge, "topic", 0));
    }
}
