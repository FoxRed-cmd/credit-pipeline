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
                .hasMessageContaining("fixtures.domain.DomainFixture");
    }
}
