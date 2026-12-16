package dev.negotex.envelope;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HashChainProofTest {

    @Test
    void preservesExistingUtf8HashFormat() {
        var timestamp = Instant.parse("2026-12-02T18:00:00.123456789Z");

        assertEquals("dc810a8224761a8bbb38e587377a774dacb82d0c3b3724ef69616e5fc73ea4df",
                HashChainProof.genesis("initial-digest", timestamp, "1.0.0").hash());
        assertEquals("a10c05f58f40bde97a25c1871b2db1129aa3a34e3751e820e420ef0f7ce1d0ea",
                new HashChainProof("parent", "{\"name\":\"\u00e4\"}", timestamp, "handler-v1").hash());
        assertEquals("7cc55a2b3267a50619c0c721741ad731f099d395047357a153d429484e3107ea",
                ExecutionResultCanonicalizer.canonicaliseAndHash(Map.of("name", "\u00e4")));
    }

    @Test
    void transitionReturnsTheInputsUsedToHashTheOutgoingEnvelope() {
        var incoming = new Envelope("envelope", "instance", "process", "1.0.0", "parent",
                Instant.EPOCH, Instant.EPOCH, Map.of());
        var transition = incoming.transition(new HashChainStep("choice:next", "handler-v1"));

        assertEquals(new HashChainProof("parent", "choice:next",
                transition.envelope().nodeEnteredAt(), "handler-v1"), transition.proof());
        assertEquals(transition.proof().hash(), transition.envelope().previousEnvelopeHash());
    }
}
