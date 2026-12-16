package dev.negotex.ops.model;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * A node of the process graph. Edges are not part of the node (ADR-041).
 *
 * @param id      node ID, see {@link Ids#isValidId(String)}
 * @param type    one of the nine primitives
 * @param handler handler reference or plugin type; {@code null} if none
 * @param config  primitive-specific settings (e.g. expectedBranches, mergeStrategy);
 *                promoted to typed fields once a validator needs them
 */
public record NodeDefinition(String id, NodeType type, String handler, Map<String, Object> config) {

    public NodeDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(type, "type");
        handler = (handler == null || handler.isBlank()) ? null : handler.trim();
        config = config == null ? Map.of() : Map.copyOf(config);
    }

    public NodeDefinition(String id, NodeType type) {
        this(id, type, null, null);
    }

    public NodeDefinition(String id, NodeType type, String handler) {
        this(id, type, handler, null);
    }

    public Optional<String> handlerRef() {
        return Optional.ofNullable(handler);
    }
}
