package dev.negotex.runtime;

import dev.negotex.error.NegotexException;
import org.springframework.boot.diagnostics.AbstractFailureAnalyzer;
import org.springframework.boot.diagnostics.FailureAnalysis;

/**
 * Reports a {@link NegotexException} that stops the startup (manifest, handler loading,
 * extractors) with its error, message and log context. Without it Spring Boot prints only
 * {@code toString()}, which Guard4j keeps free of context.
 */
class NegotexFailureAnalyzer extends AbstractFailureAnalyzer<NegotexException> {

    @Override
    protected FailureAnalysis analyze(Throwable rootFailure, NegotexException cause) {
        return new FailureAnalysis(
                cause.error().name() + ": " + cause.getMessage() + cause.logContextLine(),
                "Correct the runtime manifest or the handler artifacts named above and restart.",
                cause);
    }
}
