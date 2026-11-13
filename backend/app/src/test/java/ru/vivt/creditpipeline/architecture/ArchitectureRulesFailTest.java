package ru.vivt.creditpipeline.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClass;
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
                .hasMessageContaining("fixtures.adapter.web.WebFixture");
    }

    @Test
    void domainRuleFailsWhenDomainUsesWeb() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_USE_WEB.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.domain.DomainUsesWebFixture");
    }

    @Test
    void domainLayeringRuleFailsWhenDomainUsesUsecase() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_DEPEND_ON_OUTER_LAYERS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.domain.DomainUsesUsecaseFixture");
    }

    @Test
    void domainFrameworkRuleFailsWhenDomainUsesSpring() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_USE_FRAMEWORKS_OR_API_DTOS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.domain.DomainUsesFrameworkFixture");
    }

    @Test
    void domainFrameworkRuleFailsWhenDomainUsesHibernate() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_USE_FRAMEWORKS_OR_API_DTOS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.domain.DomainUsesHibernateFixture");
    }

    @Test
    void domainContractRuleFailsWhenDomainUsesModuleError() {
        assertThatThrownBy(() -> ArchitectureRules.DOMAIN_MUST_NOT_DEPEND_ON_MODULE_CONTRACTS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.domain.DomainUsesModuleContractFixture");
    }

    @Test
    void applicationRuleFailsWhenUsecaseUsesAdapter() {
        assertThatThrownBy(() -> ArchitectureRules.APPLICATION_MUST_NOT_DEPEND_ON_ADAPTERS.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.usecase.UsecaseUsesAdapterFixture");
    }

    @Test
    void applicationPersistenceRuleFailsWhenUsecaseUsesSpringDataOrJpa() {
        assertThatThrownBy(() -> ArchitectureRules.APPLICATION_MUST_NOT_USE_PERSISTENCE_TECHNOLOGY.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.usecase.UsecaseUsesSpringDataFixture")
                .hasMessageContaining("fixtures.usecase.UsecaseUsesJpaFixture");
    }

    @Test
    void adapterIndependenceRuleFailsForEveryAdapterKindPair() {
        assertThatThrownBy(() -> ArchitectureRules.ADAPTERS_MUST_NOT_DEPEND_ON_EACH_OTHER.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.adapter.web.WebUsesPersistenceFixture")
                .hasMessageContaining("fixtures.adapter.persistence.PersistenceUsesWebFixture")
                .hasMessageContaining("fixtures.adapter.storage.StorageUsesEventFixture")
                .hasMessageContaining("fixtures.adapter.event.EventUsesSecurityFixture")
                .hasMessageContaining("fixtures.adapter.security.SecurityUsesStorageFixture");
    }

    @Test
    void adapterIndependenceRuleGroupsTechnicalSubpackagesIntoTheirAdapterKind() {
        assertThatThrownBy(() -> ArchitectureRules.ADAPTERS_MUST_NOT_DEPEND_ON_EACH_OTHER.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.adapter.web.mapper.WebMapperUsesPersistenceEntityFixture")
                .hasMessageContaining("fixtures.adapter.persistence.repository.RepositoryUsesWebMapperFixture");
    }

    @Test
    void persistenceTechnicalRulesFailForClassesLeftInTheAdapterRoot() {
        assertThatThrownBy(() -> ArchitectureRules.PERSISTENCE_ENTITIES_MUST_LIVE_IN_ENTITY_PACKAGE.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.adapter.persistence.FlatEntity");

        assertThatThrownBy(() ->
                        ArchitectureRules.SPRING_DATA_REPOSITORIES_MUST_LIVE_IN_REPOSITORY_PACKAGE.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.adapter.persistence.FlatJpaRepository");

        assertThatThrownBy(() -> ArchitectureRules.PERSISTENCE_MAPPERS_MUST_LIVE_IN_MAPPER_PACKAGE.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.adapter.persistence.FlatPersistenceMapper");
    }

    @Test
    void webMapperRuleFailsForMapperLeftInTheAdapterRoot() {
        assertThatThrownBy(() -> ArchitectureRules.WEB_MAPPERS_MUST_LIVE_IN_MAPPER_PACKAGE.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.adapter.web.FlatWebMapper");
    }

    @Test
    void usecaseValidatorRuleFailsForValidatorLeftInServicePackage() {
        assertThatThrownBy(() -> ArchitectureRules.USECASE_VALIDATORS_MUST_LIVE_IN_VALIDATION_PACKAGE.check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.usecase.service.MisplacedValidator");
    }

    @Test
    void apiRootRuleFailsForModelLeftInTheContractRoot() {
        assertThatThrownBy(() -> ArchitectureRules.apiRootsMustContainOnlyConstants("fixtures.apiflat")
                        .check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.apiflat.FlatApiModelFixture");
    }

    @Test
    void pipelineRuleFailsWhenPipelineUsesForeignUsecase() {
        assertThatThrownBy(() -> ArchitectureRules.pipelineMustSeeOnlyOtherModuleApis("fixtures")
                        .check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.pipeline.PipelineUsesForeignUsecaseFixture");
    }

    @Test
    void adapterIndependenceRuleSeesEveryAdapterKindInProductionCode() {
        JavaClasses production = new ClassFileImporter().importPackages("ru.vivt.creditpipeline");

        assertThat(production.stream().map(JavaClass::getPackageName))
                .anyMatch(name -> name.endsWith(".adapter.web"))
                .anyMatch(name -> name.endsWith(".adapter.web.mapper"))
                .anyMatch(name -> name.endsWith(".adapter.persistence"))
                .anyMatch(name -> name.endsWith(".adapter.persistence.entity"))
                .anyMatch(name -> name.endsWith(".adapter.persistence.repository"))
                .anyMatch(name -> name.endsWith(".adapter.persistence.mapper"))
                .anyMatch(name -> name.endsWith(".adapter.storage"))
                .anyMatch(name -> name.endsWith(".adapter.storage.config"))
                .anyMatch(name -> name.endsWith(".adapter.event"))
                .anyMatch(name -> name.endsWith(".adapter.security"));
        ArchitectureRules.ADAPTERS_MUST_NOT_DEPEND_ON_EACH_OTHER.check(production);
    }

    @Test
    void emptySelectionFailsInsteadOfPassingSilently() {
        assertThatThrownBy(() -> ArchitectureRules.domainMustBeFrameworkFree("fixtures.empty.domain..")
                        .check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("no classes");
    }
}
