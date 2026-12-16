package dev.negotex.ops.model;

import java.util.Objects;
import java.util.Optional;

/**
 * A directed edge between two nodes. Its ID is always {@code {from}-to-{to}} (ADR-026).
 *
 * @param from        source node ID
 * @param to          target node ID
 * @param condition   condition expression, only meaningful on edges leaving Choice/Filter; {@code null} if none
 * @param defaultEdge whether this is the default edge of a Choice/Filter
 */
public record EdgeDefinition(String from, String to, String condition, boolean defaultEdge) {

    public EdgeDefinition {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        condition = (condition == null || condition.isBlank()) ? null : condition.trim();
    }

    public static EdgeDefinition of(String from, String to) {
        return new EdgeDefinition(from, to, null, false);
    }

    public static EdgeDefinition when(String from, String to, String condition) {
        return new EdgeDefinition(from, to, condition, false);
    }

    public static EdgeDefinition otherwise(String from, String to) {
        return new EdgeDefinition(from, to, null, true);
    }

    public String id() {
        return Ids.edgeId(from, to);
    }

    public Optional<String> conditionExpr() {
        return Optional.ofNullable(condition);
    }
}
