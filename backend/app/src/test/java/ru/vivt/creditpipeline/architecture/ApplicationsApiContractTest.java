package ru.vivt.creditpipeline.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Контракт {@code applications-api} живёт отдельным Maven-модулем и не тянет ни одной
 * зависимости: события, read-модели, порты и ошибки должны читаться без Spring, JPA и
 * сгенерированных DTO. Тест проверяет это на собранном JAR, а не на исходниках.
 */
class ApplicationsApiContractTest {

    private final JavaClasses api = new ClassFileImporter().importPackages("ru.vivt.creditpipeline.applications.api");

    @Test
    void contractIsOnTheClasspathWithEventsViewPortsAndErrors() {
        List<String> names = api.stream().map(JavaClass::getName).toList();

        assertThat(names)
                .contains(
                        "ru.vivt.creditpipeline.applications.api.event.ApplicationSubmittedEvent",
                        "ru.vivt.creditpipeline.applications.api.event.ApplicationSignedEvent",
                        "ru.vivt.creditpipeline.applications.api.event.ApplicationDeclinedEvent",
                        "ru.vivt.creditpipeline.applications.api.event.ApplicationIssuedManuallyEvent",
                        "ru.vivt.creditpipeline.applications.api.event.ApplicationDecisionMadeEvent",
                        "ru.vivt.creditpipeline.applications.api.event.DocumentsRequestedEvent",
                        "ru.vivt.creditpipeline.applications.api.model.DocumentSummary",
                        "ru.vivt.creditpipeline.applications.api.model.ApplicationFacts",
                        "ru.vivt.creditpipeline.applications.api.model.BorrowerProfileView",
                        "ru.vivt.creditpipeline.applications.api.model.AutomaticDecision",
                        "ru.vivt.creditpipeline.applications.api.model.EscalationOutcome",
                        "ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentsView",
                        "ru.vivt.creditpipeline.applications.api.port.ApplicationDocumentFlow",
                        "ru.vivt.creditpipeline.applications.api.port.ApplicationScoringView",
                        "ru.vivt.creditpipeline.applications.api.port.ApplicationDecisionFlow",
                        "ru.vivt.creditpipeline.applications.api.port.ApplicationEscalation",
                        "ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException",
                        "ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException",
                        "ru.vivt.creditpipeline.applications.api.error.BorrowerProfileRequiredException");
    }

    @Test
    void contractDependsOnNothingButTheJdk() {
        ArchitectureRules.APPLICATIONS_API_MUST_BE_LEAF.check(api);
    }

    @Test
    void leafRuleFailsWhenApiUsesSpringOrGeneratedDto() {
        JavaClasses fixtures = new ClassFileImporter().importPackages("fixtures.applications.api");

        assertThatThrownBy(() -> ArchitectureRules.apiMustBeLeaf("fixtures.applications.api..")
                        .check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.applications.api.ApiUsesSpringFixture")
                .hasMessageContaining("fixtures.applications.api.ApiUsesGeneratedDtoFixture")
                .hasMessageContaining("fixtures.applications.api.model.ApiModelUsesSpringFixture")
                .hasMessageContaining("fixtures.applications.api.port.ApiPortUsesGeneratedDtoFixture");
    }
}
