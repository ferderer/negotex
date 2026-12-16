package dev.negotex.runtime.processor;

import dev.negotex.envelope.Envelope;
import dev.negotex.envelope.ExecutionResultCanonicalizer;
import dev.negotex.envelope.HashChainProof;
import dev.negotex.handler.TriggerHandler;
import dev.negotex.persistence.EnvelopeEvent;
import dev.negotex.transport.DeliveryContext;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Processor for Trigger nodes — payload-creating strategy (ADR-014).
 * Activated externally via {@link #trigger} — does not receive transport messages.
 */
public class TriggerProcessor extends NodeProcessor {

    private final TriggerHandler handler;
    private final String processDefinitionId;
    private final String processVersion;

    public TriggerProcessor(ProcessorContext ctx, Object handler,
                            String processDefinitionId, String processVersion) {
        super(ctx);
        this.handler             = (TriggerHandler) handler;
        this.processDefinitionId = processDefinitionId;
        this.processVersion      = processVersion;
    }

    @Override
    protected void process(Envelope incoming, DeliveryContext delivery, long startedAt) {
        throw new UnsupportedOperationException(
                "TriggerProcessor receives no incoming envelopes. Use trigger() instead.");
    }

    public void trigger(Object externalEvent) {
        long startedAt = System.currentTimeMillis();

        Map<String, Object> initialPayload = handler.createPayload(externalEvent);

        String payloadHash = ExecutionResultCanonicalizer.canonicaliseAndHash(initialPayload);

        var payload = new HashMap<>(initialPayload);
        payload.put("_hash", payloadHash);

        var proof = HashChainProof.genesis(payloadHash, Instant.now(), processVersion);

        Envelope envelope = new Envelope(
                UUID.randomUUID().toString(), UUID.randomUUID().toString(),
                processDefinitionId, processVersion, proof.hash(),
                proof.timestamp(), proof.timestamp(), payload);

        ctx.publisher().publish(new EnvelopeEvent.Completion(
                envelope, ctx.nodeId(), ctx.handlerVersion(), ctx.outgoingTopics(),
                System.currentTimeMillis() - startedAt));
    }
}
