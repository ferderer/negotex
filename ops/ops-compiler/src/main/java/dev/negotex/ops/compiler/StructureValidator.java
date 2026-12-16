package dev.negotex.ops.compiler;

import dev.negotex.ops.model.Diagnostics;
import dev.negotex.ops.model.EdgeDefinition;
import dev.negotex.ops.model.Ids;
import dev.negotex.ops.model.NodeDefinition;
import dev.negotex.ops.model.NodeType;
import dev.negotex.ops.model.ProcessDefinition;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Structural validation of a {@link ProcessDefinition} (ADR-041, validation step 1).
 * Pure function: no I/O, deterministic, findings in definition order.
 *
 * <p>Not covered here: split/join pairing, handler resolution, contracts and topic checks.
 */
public final class StructureValidator {

    public static final String PROCESS_ID = "NTX-S001";
    public static final String PROCESS_VERSION = "NTX-S002";
    public static final String NODE_DUPLICATE = "NTX-S010";
    public static final String NODE_ID_FORMAT = "NTX-S011";
    public static final String NODE_ID_SEGMENT_TO = "NTX-S012";
    public static final String EDGE_UNKNOWN_SOURCE = "NTX-S020";
    public static final String EDGE_UNKNOWN_TARGET = "NTX-S021";
    public static final String EDGE_DUPLICATE = "NTX-S022";
    public static final String ARITY_INCOMING = "NTX-S030";
    public static final String ARITY_OUTGOING = "NTX-S031";
    public static final String NO_TRIGGER = "NTX-S040";
    public static final String NO_TERMINATE = "NTX-S041";
    public static final String UNREACHABLE = "NTX-S050";
    public static final String CANNOT_TERMINATE = "NTX-S051";
    public static final String HANDLER_MISSING = "NTX-S060";
    public static final String HANDLER_FORBIDDEN = "NTX-S061";
    public static final String ROUTING_UNDEFINED = "NTX-S062";
    public static final String ROUTING_AMBIGUOUS = "NTX-S063";
    public static final String CHOICE_DEFAULT = "NTX-S070";
    public static final String FILTER_DEFAULT = "NTX-S071";
    public static final String ROUTING_ON_WRONG_SOURCE = "NTX-S080";
    public static final String DEFAULT_WITH_CONDITION = "NTX-S081";

    private StructureValidator() {}

    public static Diagnostics validate(ProcessDefinition process) {
        Diagnostics d = new Diagnostics();

        checkIdentity(process, d);
        Map<String, NodeDefinition> nodes = indexNodes(process, d);
        List<EdgeDefinition> edges = acceptEdges(process, nodes, d);

        Map<String, List<EdgeDefinition>> outgoing = new LinkedHashMap<>();
        Map<String, List<EdgeDefinition>> incoming = new LinkedHashMap<>();
        for (EdgeDefinition e : edges) {
            outgoing.computeIfAbsent(e.from(), k -> new ArrayList<>()).add(e);
            incoming.computeIfAbsent(e.to(), k -> new ArrayList<>()).add(e);
        }

        for (NodeDefinition node : nodes.values()) {
            List<EdgeDefinition> out = outgoing.getOrDefault(node.id(), List.of());
            List<EdgeDefinition> in = incoming.getOrDefault(node.id(), List.of());
            checkArity(node, in.size(), out.size(), d);
            checkHandlerAndRouting(node, out, d);
        }

        checkEntryAndExit(nodes, d);
        checkReachability(nodes, edges, d);
        return d;
    }

    // --- identity -----------------------------------------------------------------------------

    private static void checkIdentity(ProcessDefinition p, Diagnostics d) {
        if (!Ids.isValidId(p.id())) {
            d.error(PROCESS_ID, "process.id",
                    "Process ID '" + p.id() + "' must consist of lower-case letters and digits separated by single hyphens");
        }
        if (!Ids.isValidVersion(p.version())) {
            d.error(PROCESS_VERSION, "process.version",
                    "Version '" + p.version() + "' must have the form MAJOR.MINOR.PATCH");
        }
    }

    // --- nodes --------------------------------------------------------------------------------

    private static Map<String, NodeDefinition> indexNodes(ProcessDefinition p, Diagnostics d) {
        Map<String, NodeDefinition> index = new LinkedHashMap<>();
        for (NodeDefinition node : p.nodes()) {
            String subject = "nodes[" + node.id() + "]";
            if (index.containsKey(node.id())) {
                d.error(NODE_DUPLICATE, subject, "Node ID '" + node.id() + "' is defined more than once");
                continue;
            }
            index.put(node.id(), node);
            if (!Ids.isValidId(node.id())) {
                d.error(NODE_ID_FORMAT, subject,
                        "Node ID '" + node.id() + "' must consist of lower-case letters and digits separated by single hyphens");
            } else if (Ids.hasSegmentTo(node.id())) {
                d.error(NODE_ID_SEGMENT_TO, subject,
                        "Node ID '" + node.id() + "' contains the segment 'to', which would make edge IDs ambiguous");
            }
        }
        return index;
    }

    // --- edges --------------------------------------------------------------------------------

    /** Reports edge problems and returns the edges that are structurally usable for further checks. */
    private static List<EdgeDefinition> acceptEdges(ProcessDefinition p, Map<String, NodeDefinition> nodes, Diagnostics d) {
        List<EdgeDefinition> accepted = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (EdgeDefinition e : p.edges()) {
            String subject = "edges[" + e.id() + "]";
            boolean known = true;
            if (!nodes.containsKey(e.from())) {
                d.error(EDGE_UNKNOWN_SOURCE, subject, "Source node '" + e.from() + "' does not exist");
                known = false;
            }
            if (!nodes.containsKey(e.to())) {
                d.error(EDGE_UNKNOWN_TARGET, subject, "Target node '" + e.to() + "' does not exist");
                known = false;
            }
            if (!known) {
                continue;
            }
            if (!seen.add(e.from() + '\u0000' + e.to())) {
                d.error(EDGE_DUPLICATE, subject, "More than one edge from '" + e.from() + "' to '" + e.to() + "'");
                continue;
            }
            NodeType sourceType = nodes.get(e.from()).type();
            boolean routing = sourceType == NodeType.CHOICE || sourceType == NodeType.FILTER;
            if (!routing && (e.condition() != null || e.defaultEdge())) {
                d.error(ROUTING_ON_WRONG_SOURCE, subject,
                        "Conditions and default edges are only allowed on edges leaving choice or filter nodes, not "
                                + sourceType.yamlName());
            }
            if (e.defaultEdge() && e.condition() != null) {
                d.error(DEFAULT_WITH_CONDITION, subject, "A default edge must not carry a condition");
            }
            accepted.add(e);
        }
        return accepted;
    }

    // --- arity --------------------------------------------------------------------------------

    private static void checkArity(NodeDefinition node, int incoming, int outgoing, Diagnostics d) {
        NodeType t = node.type();
        String subject = "nodes[" + node.id() + "]";
        if (incoming < t.minIncoming() || incoming > t.maxIncoming()) {
            d.error(ARITY_INCOMING, subject, t.yamlName() + " node: incoming edges expected "
                    + expectation(t.minIncoming(), t.maxIncoming()) + ", found " + incoming);
        }
        if (outgoing < t.minOutgoing() || outgoing > t.maxOutgoing()) {
            d.error(ARITY_OUTGOING, subject, t.yamlName() + " node: outgoing edges expected "
                    + expectation(t.minOutgoing(), t.maxOutgoing()) + ", found " + outgoing);
        }
    }

    private static String expectation(int min, int max) {
        if (min == max) {
            return "exactly " + min;
        }
        if (max == NodeType.MANY) {
            return "at least " + min;
        }
        return "between " + min + " and " + max;
    }

    // --- handler and routing ------------------------------------------------------------------

    private static void checkHandlerAndRouting(NodeDefinition node, List<EdgeDefinition> out, Diagnostics d) {
        String subject = "nodes[" + node.id() + "]";
        switch (node.type().handlerRule()) {
            case REQUIRED -> {
                if (node.handler() == null) {
                    d.error(HANDLER_MISSING, subject, node.type().yamlName() + " node requires a handler");
                }
            }
            case NONE -> {
                if (node.handler() != null) {
                    d.error(HANDLER_FORBIDDEN, subject, node.type().yamlName() + " node must not have a handler");
                }
            }
            case OPTIONAL -> { }
            case HANDLER_OR_CONDITIONS -> checkRouting(node, out, d);
        }
    }

    private static void checkRouting(NodeDefinition node, List<EdgeDefinition> out, Diagnostics d) {
        String subject = "nodes[" + node.id() + "]";
        boolean allConditioned = out.stream()
                .filter(e -> !e.defaultEdge())
                .allMatch(e -> e.condition() != null);
        boolean anyConditioned = out.stream().anyMatch(e -> e.condition() != null);

        if (node.handler() == null && !allConditioned) {
            d.error(ROUTING_UNDEFINED, subject, node.type().yamlName()
                    + " node needs a handler or a condition on every non-default outgoing edge");
        }
        if (node.handler() != null && anyConditioned) {
            d.warning(ROUTING_AMBIGUOUS, subject,
                    "Handler and edge conditions are both present; the routing strategy is ambiguous");
        }

        long defaults = out.stream().filter(EdgeDefinition::defaultEdge).count();
        if (node.type() == NodeType.CHOICE && defaults != 1) {
            d.error(CHOICE_DEFAULT, subject, "choice node needs exactly one default edge, found " + defaults);
        }
        if (node.type() == NodeType.FILTER && defaults > 1) {
            d.error(FILTER_DEFAULT, subject, "filter node allows at most one default edge, found " + defaults);
        }
    }

    // --- entry, exit, reachability ------------------------------------------------------------

    private static void checkEntryAndExit(Map<String, NodeDefinition> nodes, Diagnostics d) {
        if (idsOfType(nodes, NodeType.TRIGGER).isEmpty()) {
            d.error(NO_TRIGGER, "process", "A process needs at least one trigger node");
        }
        if (idsOfType(nodes, NodeType.TERMINATE).isEmpty()) {
            d.error(NO_TERMINATE, "process", "A process needs at least one terminate node");
        }
    }

    private static void checkReachability(Map<String, NodeDefinition> nodes, List<EdgeDefinition> edges, Diagnostics d) {
        Map<String, List<String>> successors = new LinkedHashMap<>();
        Map<String, List<String>> predecessors = new LinkedHashMap<>();
        for (EdgeDefinition e : edges) {
            successors.computeIfAbsent(e.from(), k -> new ArrayList<>()).add(e.to());
            predecessors.computeIfAbsent(e.to(), k -> new ArrayList<>()).add(e.from());
        }

        List<String> triggers = idsOfType(nodes, NodeType.TRIGGER);
        if (!triggers.isEmpty()) {
            Set<String> reached = traverse(triggers, successors);
            for (String id : nodes.keySet()) {
                if (!reached.contains(id)) {
                    d.error(UNREACHABLE, "nodes[" + id + "]", "Node is not reachable from any trigger");
                }
            }
        }

        List<String> terminates = idsOfType(nodes, NodeType.TERMINATE);
        if (!terminates.isEmpty()) {
            Set<String> canEnd = traverse(terminates, predecessors);
            for (String id : nodes.keySet()) {
                if (!canEnd.contains(id)) {
                    d.error(CANNOT_TERMINATE, "nodes[" + id + "]", "No terminate node can be reached from this node");
                }
            }
        }
    }

    private static List<String> idsOfType(Map<String, NodeDefinition> nodes, NodeType type) {
        return nodes.values().stream().filter(n -> n.type() == type).map(NodeDefinition::id).toList();
    }

    private static Set<String> traverse(List<String> starts, Map<String, List<String>> adjacency) {
        Set<String> visited = new HashSet<>(starts);
        Deque<String> queue = new ArrayDeque<>(starts);
        while (!queue.isEmpty()) {
            for (String next : adjacency.getOrDefault(queue.poll(), List.of())) {
                if (visited.add(next)) {
                    queue.add(next);
                }
            }
        }
        return visited;
    }
}
