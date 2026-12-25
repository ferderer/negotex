package dev.negotex.error;

import dev.guard4j.error.Category;
import dev.guard4j.error.Severity;

public enum NegotexRuntimeError implements NegotexError {

    // Manifest
    MANIFEST_NOT_FOUND("Runtime manifest file not found", Category.SYSTEM, Severity.ERROR),
    MANIFEST_NOT_READABLE("Runtime manifest file exists but is not readable", Category.SYSTEM, Severity.ERROR),
    MANIFEST_INVALID("Runtime manifest cannot be parsed", Category.SYSTEM, Severity.ERROR),

    // Handler artifacts
    ARTIFACT_NOT_FOUND("Handler artifact not found", Category.SYSTEM, Severity.ERROR),
    ARTIFACT_LOAD_FAILED("Handler artifact could not be loaded", Category.SYSTEM, Severity.ERROR),

    // Handler resolution
    HANDLER_CLASS_NOT_FOUND("Handler class not found in artifacts", Category.SYSTEM, Severity.ERROR),
    HANDLER_NOT_TASK_HANDLER("Handler does not directly implement TaskHandler<I, O>", Category.SYSTEM, Severity.ERROR),
    HANDLER_TYPE_ARGUMENT_NOT_CLASS("Type argument of TaskHandler is not a concrete class", Category.SYSTEM, Severity.ERROR),
    HANDLER_INSTANTIATION_FAILED("Handler could not be instantiated", Category.SYSTEM, Severity.ERROR),
    PURE_HANDLER_NO_CONSTRUCTOR("PURE handler requires a public no-arg constructor", Category.SYSTEM, Severity.ERROR),
    DIRTY_HANDLER_INSTANTIATION_FAILED(
        "DIRTY handler instantiation failed; check the @Configuration beans in the handler JAR",
        Category.SYSTEM, Severity.ERROR),
    EXTRACTOR_NOT_FOUND("Generated extractor class not found; compile the handler JAR with "
        + "negotex-annotation-processor on the annotation processor path", Category.SYSTEM, Severity.ERROR),
    INSERTER_NOT_FOUND("Generated inserter class not found; compile the handler JAR with "
        + "negotex-annotation-processor on the annotation processor path", Category.SYSTEM, Severity.ERROR),

    // Infrastructure
    KAFKA_CONNECTION_FAILED("Cannot connect to Kafka broker", Category.EXTERNAL, Severity.ERROR),
    VALKEY_CONNECTION_FAILED("Cannot connect to Valkey", Category.EXTERNAL, Severity.ERROR),
    TIMESCALEDB_CONNECTION_FAILED("Cannot connect to TimescaleDB", Category.EXTERNAL, Severity.ERROR),

    // Validation
    MANIFEST_NODE_MISMATCH("Node in manifest not assigned to this runtime instance", Category.SYSTEM, Severity.ERROR),
    DIRTY_HANDLER_NO_GOVERNANCE("DIRTY handler has no governance policy in manifest", Category.SYSTEM, Severity.ERROR),
    EXTRACTOR_INSTANTIATION_FAILED("Extractor or inserter could not be instantiated", Category.SYSTEM, Severity.ERROR),
    EXTRACTOR_CONSTRUCTOR_NOT_FOUND("Extractor or inserter has no constructor taking PayloadConversions; "
        + "annotation processor and runtime API versions differ", Category.SYSTEM, Severity.ERROR),
    ENVELOPE_SERIALISATION_FAILED("Envelope could not be serialised for Kafka transport", Category.SYSTEM, Severity.ERROR),
    ENVELOPE_DESERIALISATION_FAILED("Envelope bytes could not be deserialised — possible protocol version mismatch", Category.SYSTEM, Severity.ERROR);

    private final String message;
    private final Category category;
    private final Severity severity;

    NegotexRuntimeError(String message, Category category, Severity severity) {
        this.message = message;
        this.category = category;
        this.severity = severity;
    }

    @Override
    public String message() {
        return message;
    }

    @Override
    public Category category() {
        return category;
    }

    @Override
    public Severity severity() {
        return severity;
    }
}
