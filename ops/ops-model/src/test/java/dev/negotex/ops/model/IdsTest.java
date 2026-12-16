package dev.negotex.ops.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class IdsTest {

    @Test
    void acceptsLowerCaseSegmentsSeparatedBySingleHyphens() {
        assertTrue(Ids.isValidId("credit-check"));
        assertTrue(Ids.isValidId("step2"));
        assertTrue(Ids.isValidId("a"));
    }

    @Test
    void rejectsEverythingElse() {
        for (String bad : new String[] {"", "Credit", "a_b", "a.b", "-a", "a-", "a--b", "a b"}) {
            assertFalse(Ids.isValidId(bad), bad);
        }
        assertFalse(Ids.isValidId(null));
    }

    @Test
    void segmentToIsDetectedAnywhere() {
        assertTrue(Ids.hasSegmentTo("go-to-market"));
        assertTrue(Ids.hasSegmentTo("to-do"));
        assertTrue(Ids.hasSegmentTo("send-to"));
        assertTrue(Ids.hasSegmentTo("to"));
    }

    @Test
    void segmentsThatMerelyContainToAreFine() {
        assertFalse(Ids.hasSegmentTo("tomorrow"));
        assertFalse(Ids.hasSegmentTo("auto-check"));
        assertFalse(Ids.hasSegmentTo("stop"));
    }

    @Test
    void versionMustBeThreePartNumeric() {
        assertTrue(Ids.isValidVersion("1.3.0"));
        assertFalse(Ids.isValidVersion("1.3"));
        assertFalse(Ids.isValidVersion("v1.3.0"));
        assertFalse(Ids.isValidVersion("1.3.0-rc1"));
    }

    @Test
    void edgeIdJoinsWithTo() {
        assertEquals("start-to-validate", Ids.edgeId("start", "validate"));
        assertEquals("start-to-validate", EdgeDefinition.of("start", "validate").id());
    }
}
