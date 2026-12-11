package es.ull.simulation.hta.osdi;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Objects;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import es.ull.simulation.hta.osdi.ontology.OSDiTest;

/**
 * Checks the runDES command of {@link OSDiMain}.
 */
@OSDiTest
@DisplayName("runDES command of OSDiMain")
class TestOSDiMainRunDES {

    @Test
    @DisplayName("runDES without --outputs reports the missing option instead of failing")
    void reportsMissingOutputs() throws Exception {
        final String ontology = Objects.requireNonNull(TestOSDiMainRunDES.class.getResource("/OSDi_test.ttl")).toString();
        try (LogCapture log = LogCapture.start()) {
            OSDiMain.main(new String[] { "runDES", "--osdiPath", ontology, "--osdiExperiment", "TEST_Experiment1" });
            assertTrue(log.getMessages().stream().anyMatch(message -> message.startsWith("ERROR ") && message.contains("--outputs")), log.getMessages().toString());
            assertTrue(log.getMessages().stream().noneMatch(message -> message.contains("Error running DES")), log.getMessages().toString());
        }
    }
}
