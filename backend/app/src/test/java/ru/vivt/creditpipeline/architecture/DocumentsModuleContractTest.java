package ru.vivt.creditpipeline.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Границы эталонного модуля документов: {@code documents-api} — листовой контракт, а
 * {@code documents-domain} не знает о Spring, JPA, сгенерированных DTO и внешних слоях.
 * Правила проверяются на собранных JAR-ах и дополнительно падают на фикстурах.
 */
class DocumentsModuleContractTest {

    private final JavaClasses api = new ClassFileImporter().importPackages("ru.vivt.creditpipeline.documents.api");

    private final JavaClasses domain =
            new ClassFileImporter().importPackages("ru.vivt.creditpipeline.documents.domain");

    @Test
    void apiExposesLimitsAndErrorsWithoutFrameworks() {
        List<String> names = api.stream().map(JavaClass::getName).toList();

        assertThat(names)
                .contains(
                        "ru.vivt.creditpipeline.documents.api.DocumentLimits",
                        "ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException",
                        "ru.vivt.creditpipeline.documents.api.error.DocumentStorageException",
                        "ru.vivt.creditpipeline.documents.api.error.DocumentTooLargeException",
                        "ru.vivt.creditpipeline.documents.api.error.UnsupportedMediaTypeException");
        ArchitectureRules.DOCUMENTS_API_MUST_BE_LEAF.check(api);
    }

    @Test
    void domainExposesTypesAndPolicyWithoutFrameworks() {
        List<String> names = domain.stream().map(JavaClass::getName).toList();

        assertThat(names)
                .contains(
                        "ru.vivt.creditpipeline.documents.domain.model.Document",
                        "ru.vivt.creditpipeline.documents.domain.model.DocumentType",
                        "ru.vivt.creditpipeline.documents.domain.service.DocumentPackagePolicy");
        ArchitectureRules.DOCUMENTS_DOMAIN_MUST_BE_FRAMEWORK_FREE.check(domain);
    }

    @Test
    void apiLeafRuleFailsWhenApiUsesSpring() {
        JavaClasses fixtures = new ClassFileImporter().importPackages("fixtures.documents.api");

        assertThatThrownBy(() -> ArchitectureRules.documentsApiMustBeLeaf("fixtures.documents.api..")
                        .check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.documents.api.ApiUsesSpringFixture");
    }

    @Test
    void domainRuleFailsWhenDomainUsesJpaHibernateOrGeneratedDto() {
        JavaClasses fixtures = new ClassFileImporter().importPackages("fixtures.documents.domain");

        assertThatThrownBy(() -> ArchitectureRules.documentsDomainMustBeFrameworkFree("fixtures.documents.domain..")
                        .check(fixtures))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("fixtures.documents.domain.DomainUsesJpaFixture")
                .hasMessageContaining("fixtures.documents.domain.DomainUsesHibernateFixture")
                .hasMessageContaining("fixtures.documents.domain.DomainUsesGeneratedDtoFixture");
    }
}
