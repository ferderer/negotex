package dev.negotex.ops.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Checks {@link TopicNames} against the shared vectors in {@code protocol/topic-naming-vectors.json}. */
class TopicNamesVectorsTest {

    private static JsonNode vectors() throws Exception {
        Path file = Path.of(System.getProperty("protocol.dir", "../../protocol"), "topic-naming-vectors.json");
        return JsonMapper.builder().build().readTree(Files.readString(file));
    }

    @TestFactory
    List<DynamicTest> buildVectors() throws Exception {
        List<DynamicTest> tests = new ArrayList<>();
        for (JsonNode v : vectors().get("build")) {
            String expected = v.get("expected").asString();
            tests.add(DynamicTest.dynamicTest("build " + expected, () -> {
                String p = v.get("processId").asString();
                String ver = v.get("version").asString();
                String actual = switch (v.get("kind").asString()) {
                    case "edge" -> TopicNames.edge(p, ver, v.get("from").asString(), v.get("to").asString());
                    case "dlq" -> TopicNames.dlq(p, ver, v.get("node").asString());
                    case "consumerGroup" -> TopicNames.consumerGroup(p, ver, v.get("node").asString());
                    default -> throw new IllegalStateException("unknown kind in vectors: " + v);
                };
                assertEquals(expected, actual);
            }));
        }
        return tests;
    }

    @TestFactory
    List<DynamicTest> parseVectors() throws Exception {
        List<DynamicTest> tests = new ArrayList<>();
        for (JsonNode v : vectors().get("parse")) {
            String topic = v.get("topic").asString();
            tests.add(DynamicTest.dynamicTest("parse " + topic, () -> {
                var parsed = TopicNames.parse(topic).orElseThrow(() -> new AssertionError("not parsed: " + topic));
                JsonNode e = v.get("expected");
                assertEquals(e.get("processId").asString(), parsed.processId());
                assertEquals(e.get("version").asString(), parsed.version());
                assertEquals(e.get("kind").asString(), parsed.kind().name().toLowerCase());
                assertEquals(e.get("name").asString(), parsed.name());
                if (parsed.kind() == TopicNames.Kind.EDGE) {
                    assertEquals(e.get("from").asString(), parsed.from());
                    assertEquals(e.get("to").asString(), parsed.to());
                }
            }));
        }
        return tests;
    }

    @TestFactory
    List<DynamicTest> invalidVectors() throws Exception {
        List<DynamicTest> tests = new ArrayList<>();
        for (JsonNode v : vectors().get("invalid")) {
            String topic = v.get("topic").asString();
            tests.add(DynamicTest.dynamicTest("reject " + topic + " (" + v.get("why").asString() + ")",
                    () -> assertTrue(TopicNames.parse(topic).isEmpty(), "must be rejected: " + topic)));
        }
        return tests;
    }

    @Test
    void vectorsAreNotEmpty() throws Exception {
        JsonNode v = vectors();
        assertTrue(v.get("build").size() >= 3);
        assertTrue(v.get("parse").size() >= 3);
        assertTrue(v.get("invalid").size() >= 5);
    }
}
