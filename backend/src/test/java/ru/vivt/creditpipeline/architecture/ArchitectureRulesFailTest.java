package ru.vivt.creditpipeline.architecture;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

/**
 * Доказывает, что правила действительно падают на нарушениях, а не проходят тривиально.
 * Классы-нарушители лежат в пакете {@code fixtures}, вне сканируемого домена.
 */
class ArchitectureRulesFailTest {

    private final JavaClasses fixtures = new ClassFileImporter().importPackages("fixtures");

    @Test
    void webRuleFailsWhenWebUsesRepository() {
        assertThatThrownBy(() -> ArchitectureRules.WEB_MUST_NOT_USE_REPOSITORIES.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.web.WebFixture");
    }

    @Test
    void domainRuleFailsWhenDomainUsesWeb() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_USE_WEB.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.CoreFixture");
    }

    @Test
    void domainLayeringRuleFailsWhenDomainUsesApplication() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_DEPEND_ON_OUTER_LAYERS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.domain.model.DomainUsesApplicationFixture");
    }

    @Test
    void domainFrameworkRuleFailsWhenDomainUsesSpring() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_USE_FRAMEWORKS_OR_API_DTOS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.domain.model.DomainUsesFrameworkFixture");
    }

    @Test
    void domainContractRuleFailsWhenDomainUsesModuleError() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_DEPEND_ON_MODULE_CONTRACTS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.domain.model.DomainUsesErrorFixture");
    }

    @Test
    void applicationRuleFailsWhenApplicationUsesAdapter() {
        assertThatThrownBy(() -> ArchitectureRules.APPLICATION_MUST_NOT_DEPEND_ON_ADAPTERS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.application.service.ApplicationUsesAdapterFixture");
    }

    @Test
    void applicationPersistenceRuleFailsWhenApplicationUsesSpringData() {
        assertThatThrownBy(() -> ArchitectureRules.APPLICATION_MUST_NOT_USE_PERSISTENCE_TECHNOLOGY.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.application.service.ApplicationUsesSpringDataFixture");
    }

    @Test
    void webAdapterRuleFailsWhenWebUsesPersistence() {
        assertThatThrownBy(() -> ArchitectureRules.WEB_ADAPTER_MUST_NOT_USE_PERSISTENCE_ADAPTER.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.adapter.in.web.WebUsesPersistenceFixture");
    }

    @Test
    void persistenceAdapterRuleFailsWhenPersistenceUsesWeb() {
        assertThatThrownBy(() -> ArchitectureRules.PERSISTENCE_ADAPTER_MUST_NOT_USE_WEB_ADAPTER.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.core.adapter.out.persistence.adapter.PersistenceUsesWebFixture");
    }
}
