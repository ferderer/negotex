package dev.negotex.ops.model;

import java.util.List;
import java.util.Objects;

/**
 * Normalised, immutable process definition: the output of the parse stage (ADR-041).
 * Construction does not validate; validators report problems as {@link Diagnostics}.
 */
public record ProcessDefinition(String id, String version, List<NodeDefinition> nodes, List<EdgeDefinition> edges) {

    public ProcessDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(version, "version");
        nodes = List.copyOf(Objects.requireNonNull(nodes, "nodes"));
        edges = List.copyOf(Objects.requireNonNull(edges, "edges"));
    }
}
