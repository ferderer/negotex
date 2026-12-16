package dev.negotex.envelope;

import java.time.Instant;
import java.util.Map;

/**
 * Immutable execution unit flowing through a Negotex process graph.
 *
 * <p>{@code _hash} — SHA-256 of the initial payload, computed at the Trigger node.
 * Persists unchanged through the process instance. Used by Join for merge verification.
 *
 * <p>{@code previousEnvelopeHash} — ADR-028 chain hash. Advanced by
 * {@link #enterNode(HashChainStep)} at every node transition:
 * {@code SHA-256(previousHash || executionResult || timestamp || handlerVersion)}.
 * {@code processVersion} is NOT used in the hash — {@code handlerVersion} from the
 * {@link HashChainStep} is the sole version input, as required by ADR-028.
 */
public record Envelope(
        String envelopeId,
        String processInstanceId,
        String processDefinitionId,
        String processVersion,
        String previousEnvelopeHash,
        Instant createdAt,
        Instant nodeEnteredAt,
        Map<String, Object> payload
) {
    public Envelope {
        payload = Map.copyOf(payload);
    }

    /** Return a new envelope with an updated payload (additive enrichment). */
    public Envelope withPayload(Map<String, Object> newPayload) {
        return new Envelope(
                envelopeId, processInstanceId, processDefinitionId, processVersion,
                previousEnvelopeHash, createdAt, nodeEnteredAt, newPayload);
    }

    /**
     * Return a new envelope stamped with the current node entry time and with
     * the hash chain advanced (ADR-028).
     *
     * <p>Hash formula:
     * {@code SHA-256(previousEnvelopeHash || step.executionResult() || timestamp || step.handlerVersion())}
     *
     * <p>Both fields of {@link HashChainStep} are required — the type enforces
     * this so processors cannot accidentally omit either.
     *
     * @param step the execution result and handler version for this transition
     */
    public Envelope enterNode(HashChainStep step) {
        return transition(step).envelope();
    }

    /** Advance the chain and retain the exact inputs for future audit capture. */
    public Transition transition(HashChainStep step) {
        var proof = new HashChainProof(previousEnvelopeHash, step.executionResult(),
                Instant.now(), step.handlerVersion());
        var outgoing = new Envelope(
                envelopeId, processInstanceId, processDefinitionId, processVersion,
                proof.hash(), createdAt, proof.timestamp(), payload);
        return new Transition(outgoing, proof);
    }

    public record Transition(Envelope envelope, HashChainProof proof) {}
}
