package dev.negotex.ops.model;

import java.util.Objects;

/**
 * One finding of a validator.
 *
 * @param severity ERROR blocks deployment
 * @param code     stable code, e.g. {@code NTX-S010}; never reused for a different meaning
 * @param subject  logical path of the offending element, e.g. {@code nodes[validate]} or {@code edges[a-to-b]};
 *                 the parser can map it to a source line
 * @param message  human-readable explanation
 */
public record Diagnostic(Severity severity, String code, String subject, String message) {

    public Diagnostic {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(message, "message");
    }

    @Override
    public String toString() {
        return severity + " " + code + " " + subject + ": " + message;
    }
}
