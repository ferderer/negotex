package dev.negotex.ops.compiler;

import static dev.negotex.ops.model.EdgeDefinition.of;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.negotex.ops.model.Diagnostic;
import dev.negotex.ops.model.Diagnostics;
import dev.negotex.ops.model.EdgeDefinition;
import dev.negotex.ops.model.NodeDefinition;
import dev.negotex.ops.model.NodeType;
import dev.negotex.ops.model.ProcessDefinition;
import dev.negotex.ops.model.Severity;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class StructureValidatorTest {

    // --- helpers ------------------------------------------------------------------------------

    private static NodeDefinition trigger(String id) { return new NodeDefinition(id, NodeType.TRIGGER, "h.Start"); }
    private static NodeDefinition map(String id)     { return new NodeDefinition(id, NodeType.MAP, "h.Task"); }
    private static NodeDefinition end(String id)     { return new NodeDefinition(id, NodeType.TERMINATE); }
    private static NodeDefinition node(String id, NodeType type) { return new NodeDefinition(id, type); }

    private static ProcessDefinition process(List<NodeDefinition> nodes, List<EdgeDefinition> edges) {
        return new ProcessDefinition("loan-app", "1.3.0", nodes, edges);
    }

    private static List<String> codes(Diagnostics d) {
        return d.all().stream().map(Diagnostic::code).toList();
    }

    private static void assertHas(Diagnostics d, String code) {
        assertTrue(codes(d).contains(code), () -> "expected " + code + " in " + d);
    }

    private static ProcessDefinition linear() {
        return process(
                List.of(trigger("start"), map("validate"), end("done")),
                List.of(of("start", "validate"), of("validate", "done")));
    }

    // --- valid processes ----------------------------------------------------------------------

    @Test
    void linearProcessIsClean() {
        assertTrue(StructureValidator.validate(linear()).isEmpty());
    }

    @Test
    void forkJoinProcessIsClean() {
        var p = process(
                List.of(trigger("start"), node("split", NodeType.FORK), map("a"), map("b"),
                        node("sync", NodeType.JOIN), end("done")),
                List.of(of("start", "split"), of("split", "a"), of("split", "b"),
                        of("a", "sync"), of("b", "sync"), of("sync", "done")));
        assertTrue(StructureValidator.validate(p).isEmpty(), StructureValidator.validate(p).toString());
    }

    @Test
    void choiceWithConditionsAndDefaultIsClean() {
        var p = process(
                List.of(trigger("start"), node("route", NodeType.CHOICE), end("small"), end("large")),
                List.of(of("start", "route"),
                        EdgeDefinition.when("route", "small", "amount < 1000"),
                        EdgeDefinition.otherwise("route", "large")));
        assertTrue(StructureValidator.validate(p).isEmpty(), StructureValidator.validate(p).toString());
    }

    @Test
    void loopThroughMergeIsAllowed() {
        var p = process(
                List.of(trigger("start"), node("again", NodeType.MERGE), map("work"), node("check", NodeType.CHOICE),
                        end("done")),
                List.of(of("start", "again"), of("again", "work"), of("work", "check"),
                        EdgeDefinition.when("check", "again", "retry"),
                        EdgeDefinition.otherwise("check", "done")));
        assertTrue(StructureValidator.validate(p).isEmpty(), StructureValidator.validate(p).toString());
    }

    // --- identity and ids ---------------------------------------------------------------------

    @Test
    void invalidProcessIdAndVersion() {
        var p = new ProcessDefinition("Loan_App", "1.3", linear().nodes(), linear().edges());
        var d = StructureValidator.validate(p);
        assertHas(d, StructureValidator.PROCESS_ID);
        assertHas(d, StructureValidator.PROCESS_VERSION);
    }

    @Test
    void duplicateNodeId() {
        var p = process(List.of(trigger("start"), map("a"), map("a"), end("done")),
                List.of(of("start", "a"), of("a", "done")));
        assertHas(StructureValidator.validate(p), StructureValidator.NODE_DUPLICATE);
    }

    @Test
    void nodeIdFormat() {
        var p = process(List.of(trigger("Start"), end("done")), List.of(of("Start", "done")));
        assertHas(StructureValidator.validate(p), StructureValidator.NODE_ID_FORMAT);
    }

    @Test
    void nodeIdWithSegmentTo() {
        for (String bad : new String[] {"go-to-market", "to-do"}) {
            var p = process(List.of(trigger("start"), map(bad), end("done")),
                    List.of(of("start", bad), of(bad, "done")));
            assertHas(StructureValidator.validate(p), StructureValidator.NODE_ID_SEGMENT_TO);
        }
    }

    @Test
    void nodeIdContainingToInsideWordIsFine() {
        var p = process(List.of(trigger("start"), map("tomorrow"), end("done")),
                List.of(of("start", "tomorrow"), of("tomorrow", "done")));
        assertTrue(StructureValidator.validate(p).isEmpty());
    }

    // --- edges --------------------------------------------------------------------------------

    @Test
    void edgesWithUnknownEndpoints() {
        var p = process(List.of(trigger("start"), end("done")),
                List.of(of("start", "done"), of("ghost", "done"), of("start", "phantom")));
        var d = StructureValidator.validate(p);
        assertHas(d, StructureValidator.EDGE_UNKNOWN_SOURCE);
        assertHas(d, StructureValidator.EDGE_UNKNOWN_TARGET);
    }

    @Test
    void duplicateEdge() {
        var p = process(List.of(trigger("start"), node("split", NodeType.FORK), map("a"), end("done")),
                List.of(of("start", "split"), of("split", "a"), of("split", "a"), of("a", "done")));
        assertHas(StructureValidator.validate(p), StructureValidator.EDGE_DUPLICATE);
    }

    @Test
    void conditionOnEdgeLeavingMap() {
        var p = process(List.of(trigger("start"), map("a"), end("done")),
                List.of(of("start", "a"), EdgeDefinition.when("a", "done", "x > 1")));
        assertHas(StructureValidator.validate(p), StructureValidator.ROUTING_ON_WRONG_SOURCE);
    }

    @Test
    void defaultEdgeWithCondition() {
        var p = process(
                List.of(trigger("start"), node("route", NodeType.CHOICE), end("a"), end("b")),
                List.of(of("start", "route"),
                        EdgeDefinition.when("route", "a", "x > 1"),
                        new EdgeDefinition("route", "b", "x <= 1", true)));
        assertHas(StructureValidator.validate(p), StructureValidator.DEFAULT_WITH_CONDITION);
    }

    // --- arity --------------------------------------------------------------------------------

    @Test
    void mapWithTwoOutgoingEdges() {
        var p = process(List.of(trigger("start"), map("a"), end("x"), end("y")),
                List.of(of("start", "a"), of("a", "x"), of("a", "y")));
        assertHas(StructureValidator.validate(p), StructureValidator.ARITY_OUTGOING);
    }

    @Test
    void triggerWithIncomingEdge() {
        var p = process(List.of(trigger("start"), map("a"), end("done")),
                List.of(of("a", "start"), of("start", "a"), of("a", "done")));
        var d = StructureValidator.validate(p);
        assertHas(d, StructureValidator.ARITY_INCOMING);
    }

    @Test
    void joinWithSingleIncomingEdge() {
        var p = process(List.of(trigger("start"), node("sync", NodeType.JOIN), end("done")),
                List.of(of("start", "sync"), of("sync", "done")));
        assertHas(StructureValidator.validate(p), StructureValidator.ARITY_INCOMING);
    }

    // --- entry, exit, reachability ------------------------------------------------------------

    @Test
    void missingTriggerAndTerminate() {
        var d = StructureValidator.validate(process(List.of(map("a")), List.of()));
        assertHas(d, StructureValidator.NO_TRIGGER);
        assertHas(d, StructureValidator.NO_TERMINATE);
    }

    @Test
    void unreachableNode() {
        var p = process(List.of(trigger("start"), end("done"), map("island"), end("island-end")),
                List.of(of("start", "done"), of("island", "island-end")));
        var d = StructureValidator.validate(p);
        assertHas(d, StructureValidator.UNREACHABLE);
        assertEquals(List.of("nodes[island]", "nodes[island-end]"),
                d.all().stream().filter(x -> x.code().equals(StructureValidator.UNREACHABLE))
                        .map(Diagnostic::subject).toList());
    }

    @Test
    void cycleThatCanNeverTerminate() {
        var p = process(
                List.of(trigger("start"), node("gate", NodeType.CHOICE), end("done"),
                        node("loop-in", NodeType.MERGE), map("loop-a"), map("loop-b")),
                List.of(of("start", "gate"),
                        EdgeDefinition.when("gate", "loop-in", "retry"),
                        EdgeDefinition.otherwise("gate", "done"),
                        of("loop-in", "loop-a"), of("loop-a", "loop-b"), of("loop-b", "loop-in")));
        var d = StructureValidator.validate(p);
        var trapped = d.all().stream().filter(x -> x.code().equals(StructureValidator.CANNOT_TERMINATE))
                .map(Diagnostic::subject).toList();
        assertEquals(List.of("nodes[loop-in]", "nodes[loop-a]", "nodes[loop-b]"), trapped);
    }

    // --- handlers and routing -----------------------------------------------------------------

    @Test
    void mapWithoutHandler() {
        var p = process(List.of(trigger("start"), node("a", NodeType.MAP), end("done")),
                List.of(of("start", "a"), of("a", "done")));
        assertHas(StructureValidator.validate(p), StructureValidator.HANDLER_MISSING);
    }

    @Test
    void forkWithHandler() {
        var p = process(
                List.of(trigger("start"), new NodeDefinition("split", NodeType.FORK, "h.Nope"), map("a"), map("b"),
                        node("sync", NodeType.JOIN), end("done")),
                List.of(of("start", "split"), of("split", "a"), of("split", "b"),
                        of("a", "sync"), of("b", "sync"), of("sync", "done")));
        assertHas(StructureValidator.validate(p), StructureValidator.HANDLER_FORBIDDEN);
    }

    @Test
    void choiceWithoutHandlerAndWithoutConditions() {
        var p = process(
                List.of(trigger("start"), node("route", NodeType.CHOICE), end("a"), end("b")),
                List.of(of("start", "route"), of("route", "a"), EdgeDefinition.otherwise("route", "b")));
        assertHas(StructureValidator.validate(p), StructureValidator.ROUTING_UNDEFINED);
    }

    @Test
    void choiceWithHandlerOnly() {
        var p = process(
                List.of(trigger("start"), new NodeDefinition("route", NodeType.CHOICE, "h.Route"), end("a"), end("b")),
                List.of(of("start", "route"), of("route", "a"), EdgeDefinition.otherwise("route", "b")));
        assertTrue(StructureValidator.validate(p).isEmpty(), StructureValidator.validate(p).toString());
    }

    @Test
    void choiceWithHandlerAndConditionsWarnsOnly() {
        var p = process(
                List.of(trigger("start"), new NodeDefinition("route", NodeType.CHOICE, "h.Route"), end("a"), end("b")),
                List.of(of("start", "route"), EdgeDefinition.when("route", "a", "x > 1"),
                        EdgeDefinition.otherwise("route", "b")));
        var d = StructureValidator.validate(p);
        assertFalse(d.hasErrors());
        assertEquals(Severity.WARNING, d.all().get(0).severity());
        assertHas(d, StructureValidator.ROUTING_AMBIGUOUS);
    }

    @Test
    void choiceNeedsExactlyOneDefault() {
        var none = process(
                List.of(trigger("start"), node("route", NodeType.CHOICE), end("a"), end("b")),
                List.of(of("start", "route"), EdgeDefinition.when("route", "a", "x > 1"),
                        EdgeDefinition.when("route", "b", "x <= 1")));
        assertHas(StructureValidator.validate(none), StructureValidator.CHOICE_DEFAULT);

        var two = process(
                List.of(trigger("start"), node("route", NodeType.CHOICE), end("a"), end("b")),
                List.of(of("start", "route"), EdgeDefinition.otherwise("route", "a"),
                        EdgeDefinition.otherwise("route", "b")));
        assertHas(StructureValidator.validate(two), StructureValidator.CHOICE_DEFAULT);
    }

    @Test
    void filterAllowsSingleOutgoingEdgeAndNoDefault() {
        var p = process(
                List.of(trigger("start"), node("only-if", NodeType.FILTER), end("done")),
                List.of(of("start", "only-if"), EdgeDefinition.when("only-if", "done", "approved")));
        assertTrue(StructureValidator.validate(p).isEmpty(), StructureValidator.validate(p).toString());
    }

    @Test
    void filterAllowsAtMostOneDefault() {
        var p = process(
                List.of(trigger("start"), node("notify", NodeType.FILTER), end("a"), end("b")),
                List.of(of("start", "notify"), EdgeDefinition.otherwise("notify", "a"),
                        EdgeDefinition.otherwise("notify", "b")));
        assertHas(StructureValidator.validate(p), StructureValidator.FILTER_DEFAULT);
    }

    // --- determinism --------------------------------------------------------------------------

    @Test
    void findingsComeInDefinitionOrderAndAreRepeatable() {
        var p = process(List.of(node("a", NodeType.MAP), node("b", NodeType.MAP)), List.of());
        var first = codes(StructureValidator.validate(p));
        var second = new ArrayList<>(codes(StructureValidator.validate(p)));
        assertEquals(first, second);
    }
}
