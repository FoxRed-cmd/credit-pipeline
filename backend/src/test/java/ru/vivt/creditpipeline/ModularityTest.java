package ru.vivt.creditpipeline;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

class ModularityTest {

    private final ApplicationModules modules = ApplicationModules.of(CreditPipelineApplication.class);

    @Test
    void moduleBoundariesFormAValidDirectedGraph() {
        modules.verify();
    }

    @Test
    void coreAndFiveSatellitesAreModules() {
        assertThat(modules.stream().map(module -> module.getIdentifier().toString()))
                .contains("core", "documents", "scoring", "decision", "notification", "audit");
    }
}
