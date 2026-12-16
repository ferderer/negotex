package dev.negotex.ops.model;

import java.util.Locale;
import java.util.Optional;

/**
 * The nine node primitives (ADR-006) with their structural rules.
 * Edge arity and handler rule live here so that validators stay table-driven.
 */
public enum NodeType {

    //            in-min  in-max  out-min out-max  handler rule
    TRIGGER(      0,      0,      1,      1,       HandlerRule.REQUIRED),
    MAP(          1,      1,      1,      1,       HandlerRule.REQUIRED),
    FORK(         1,      1,      2,      NodeType.MANY, HandlerRule.NONE),
    JOIN(         2,      NodeType.MANY, 1, 1,     HandlerRule.OPTIONAL),
    CHOICE(       1,      1,      2,      NodeType.MANY, HandlerRule.HANDLER_OR_CONDITIONS),
    MERGE(        2,      NodeType.MANY, 1, 1,     HandlerRule.NONE),
    FILTER(       1,      1,      1,      NodeType.MANY, HandlerRule.HANDLER_OR_CONDITIONS),
    WAIT(         1,      1,      1,      1,       HandlerRule.REQUIRED),
    TERMINATE(    1,      1,      0,      0,       HandlerRule.OPTIONAL);

    /** Upper bound meaning "no limit". */
    public static final int MANY = Integer.MAX_VALUE;

    /** Whether a node of this type needs, may have, or must not have a handler. */
    public enum HandlerRule {
        REQUIRED,
        OPTIONAL,
        NONE,
        /** Choice/Filter: either a handler selects the edges, or every non-default edge carries a condition. */
        HANDLER_OR_CONDITIONS
    }

    private final int minIncoming;
    private final int maxIncoming;
    private final int minOutgoing;
    private final int maxOutgoing;
    private final HandlerRule handlerRule;

    NodeType(int minIncoming, int maxIncoming, int minOutgoing, int maxOutgoing, HandlerRule handlerRule) {
        this.minIncoming = minIncoming;
        this.maxIncoming = maxIncoming;
        this.minOutgoing = minOutgoing;
        this.maxOutgoing = maxOutgoing;
        this.handlerRule = handlerRule;
    }

    public int minIncoming() { return minIncoming; }
    public int maxIncoming() { return maxIncoming; }
    public int minOutgoing() { return minOutgoing; }
    public int maxOutgoing() { return maxOutgoing; }
    public HandlerRule handlerRule() { return handlerRule; }

    /** Name as written in the YAML process definition, e.g. {@code map}. */
    public String yamlName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<NodeType> fromYaml(String value) {
        if (value == null) {
            return Optional.empty();
        }
        String normalised = value.trim().toUpperCase(Locale.ROOT);
        for (NodeType type : values()) {
            if (type.name().equals(normalised)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
