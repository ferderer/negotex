package dev.negotex;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import dev.guard4j.archunit.Guard4jRules;
import org.junit.jupiter.api.Test;

/**
 * Guard4j's rules over the kit: errors are enums, only Guard4j exceptions carry them, no exception
 * message is exposed, and payload conversion attaches no cause, since Jackson's messages can quote
 * payload values. {@code EnvelopeSerializer} shares its package with the Kafka transport, which keeps
 * its cause; {@code EnvelopeSerializerTest} covers it instead.
 */
class Guard4jRulesTest {

    private static final JavaClasses KIT = new ClassFileImporter().importPackages("dev.negotex");

    @Test
    void errorRules() {
        Guard4jRules.all().check(KIT);
    }

    @Test
    void noCauseInPayloadConversion() {
        Guard4jRules.noCauseIn("dev.negotex.runtime.payload..").check(KIT);
    }
}
