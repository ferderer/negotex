package dev.negotex.ops.model;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Builds and parses Kafka topic and consumer-group names (ADR-026, ADR-042).
 *
 * <p>This is deliberately a second implementation next to the one in the Java runtime kit:
 * both are checked against {@code protocol/topic-naming-vectors.json}, which is the shared truth.
 */
public final class TopicNames {

    public enum Kind { EDGE, DLQ }

    /**
     * A successfully parsed topic name.
     *
     * @param name for {@link Kind#EDGE} the edge ID {@code {from}-to-{to}}, for {@link Kind#DLQ} the node ID
     */
    public record Parsed(String processId, String version, Kind kind, String name) {

        /** Source node of an edge topic. */
        public String from() {
            requireEdge();
            return name.substring(0, name.indexOf("-to-"));
        }

        /** Target node of an edge topic. */
        public String to() {
            requireEdge();
            return name.substring(name.indexOf("-to-") + "-to-".length());
        }

        private void requireEdge() {
            if (kind != Kind.EDGE) {
                throw new IllegalStateException("not an edge topic: " + this);
            }
        }
    }

    private static final String ID = "[a-z0-9]+(?:-[a-z0-9]+)*";
    private static final Pattern TOPIC = Pattern.compile(
            "^(" + ID + ")-v(\\d+\\.\\d+\\.\\d+)\\.(edge|dlq)\\.(" + ID + ")$");

    private TopicNames() {}

    public static String edge(String processId, String version, String from, String to) {
        return prefix(processId, version) + ".edge." + Ids.edgeId(from, to);
    }

    public static String dlq(String processId, String version, String nodeId) {
        return prefix(processId, version) + ".dlq." + nodeId;
    }

    public static String consumerGroup(String processId, String version, String nodeId) {
        return prefix(processId, version) + "." + nodeId;
    }

    /** Parses an edge or DLQ topic name; empty if the name does not follow the scheme. */
    public static Optional<Parsed> parse(String topic) {
        if (topic == null) {
            return Optional.empty();
        }
        Matcher m = TOPIC.matcher(topic);
        if (!m.matches()) {
            return Optional.empty();
        }
        Kind kind = m.group(3).equals("edge") ? Kind.EDGE : Kind.DLQ;
        String name = m.group(4);
        if (kind == Kind.DLQ && Ids.hasSegmentTo(name)) {
            return Optional.empty();
        }
        if (kind == Kind.EDGE && !isValidEdgeId(name)) {
            return Optional.empty();
        }
        return Optional.of(new Parsed(m.group(1), m.group(2), kind, name));
    }

    /** An edge ID is valid if it splits at the first {@code -to-} into two valid node IDs without a {@code to} segment. */
    static boolean isValidEdgeId(String edgeId) {
        int at = edgeId.indexOf("-to-");
        if (at < 0) {
            return false;
        }
        String from = edgeId.substring(0, at);
        String to = edgeId.substring(at + "-to-".length());
        return Ids.isValidId(from) && Ids.isValidId(to) && !Ids.hasSegmentTo(from) && !Ids.hasSegmentTo(to);
    }

    private static String prefix(String processId, String version) {
        return processId + "-v" + version;
    }
}
