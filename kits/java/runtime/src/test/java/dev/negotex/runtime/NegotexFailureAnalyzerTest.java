package dev.negotex.runtime;

import dev.negotex.error.NegotexException;
import dev.negotex.error.NegotexRuntimeError;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.boot.diagnostics.FailureAnalyzer;
import org.springframework.core.io.support.SpringFactoriesLoader;

import static org.assertj.core.api.Assertions.assertThat;

class NegotexFailureAnalyzerTest {

    @Test
    void startupFailureShowsErrorMessageAndLogContext() {
        var error = new NegotexException(NegotexRuntimeError.MANIFEST_NOT_FOUND);
        error.log("path", "/etc/negotex/runtime-manifest.yaml");
        var startupFailure = new BeanCreationException("negotexRuntime", "creation failed", error);

        var analysis = new NegotexFailureAnalyzer().analyze(startupFailure);

        assertThat(analysis.getDescription()).isEqualTo(
                "MANIFEST_NOT_FOUND: Runtime manifest file not found path=/etc/negotex/runtime-manifest.yaml");
        assertThat(analysis.getCause()).isSameAs(error);
    }

    @Test
    void isRegisteredWithSpringBoot() {
        // Other analyzers need constructor arguments; only the registration of this one matters.
        var ignoreOthers = SpringFactoriesLoader.FailureHandler.handleMessage((message, failure) -> { });
        assertThat(SpringFactoriesLoader.forDefaultResourceLocation().load(FailureAnalyzer.class, null, ignoreOthers))
                .anyMatch(NegotexFailureAnalyzer.class::isInstance);
    }
}
