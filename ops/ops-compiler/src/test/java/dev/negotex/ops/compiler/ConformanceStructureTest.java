package dev.negotex.ops.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.negotex.ops.model.Diagnostic;
import dev.negotex.ops.model.EdgeDefinition;
import dev.negotex.ops.model.NodeDefinition;
import dev.negotex.ops.model.NodeType;
import dev.negotex.ops.model.ProcessDefinition;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.yaml.YAMLMapper;

/**
 * Runs the shared cases in {@code protocol/conformance/structure} through {@link StructureValidator}.
 * Findings are compared as sets of (severity, code, subject); wording and order do not matter.
 *
 * <p>The YAML-to-model glue below is test-only and handles the canonical form; it is superseded by the
 * real process parser.
 */
class ConformanceStructureTest {

    private static final YAMLMapper YAML = YAMLMapper.builder().build();
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static Path casesDir() {
        return Path.of(System.getProperty("protocol.dir", "../../protocol"), "conformance", "structure");
    }

    @TestFactory
    List<DynamicTest> cases() throws IOException {
        List<DynamicTest> tests = new ArrayList<>();
        try (Stream<Path> dirs = Files.list(casesDir())) {
            for (Path dir : dirs.filter(Files::isDirectory).sorted().toList()) {
                tests.add(DynamicTest.dynamicTest(dir.getFileName().toString(), () -> run(dir)));
            }
        }
        assertTrue(tests.size() >= 5, "conformance cases not found in " + casesDir().toAbsolutePath());
        return tests;
    }

    private static void run(Path dir) throws IOException {
        ProcessDefinition process = load(dir.resolve("process.yaml"));
        List<String> actual = StructureValidator.validate(process).all().stream()
                .map(ConformanceStructureTest::key).sorted().toList();

        List<String> expected = new ArrayList<>();
        for (JsonNode e : JSON.readTree(Files.readString(dir.resolve("expected-diagnostics.json")))) {
            expected.add(e.get("severity").asString() + " " + e.get("code").asString() + " " + e.get("subject").asString());
        }
        expected.sort(String::compareTo);

        assertEquals(expected, actual, "case " + dir.getFileName());
    }

    private static String key(Diagnostic d) {
        return d.severity() + " " + d.code() + " " + d.subject();
    }

    private static ProcessDefinition load(Path file) throws IOException {
        JsonNode root = YAML.readTree(Files.readString(file));
        JsonNode process = root.get("process");

        List<NodeDefinition> nodes = new ArrayList<>();
        for (JsonNode n : root.get("nodes")) {
            NodeType type = NodeType.fromYaml(n.get("type").asString())
                    .orElseThrow(() -> new IllegalStateException("unknown node type in " + file));
            String handler = n.has("handler") ? n.get("handler").asString() : null;
            nodes.add(new NodeDefinition(n.get("id").asString(), type, handler));
        }

        List<EdgeDefinition> edges = new ArrayList<>();
        for (JsonNode e : root.get("edges")) {
            edges.add(new EdgeDefinition(
                    e.get("from").asString(),
                    e.get("to").asString(),
                    e.has("condition") ? e.get("condition").asString() : null,
                    e.has("default") && e.get("default").asBoolean(false)));
        }
        return new ProcessDefinition(process.get("id").asString(), process.get("version").asString(), nodes, edges);
    }
}
