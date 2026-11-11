package ru.vivt.creditpipeline.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.lang.ArchRule;

/**
 * Два правила, которые не проверяет Spring Modulith.
 */
public final class ArchitectureRules {

    public static final ArchRule WEB_MUST_NOT_USE_REPOSITORIES = noClasses()
            .that()
            .resideInAPackage("..web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repository..")
            .because("web-слой обращается к сервисам, а не к репозиториям");

    public static final ArchRule DOMAIN_MUST_NOT_USE_WEB = noClasses()
            .that()
            .resideInAnyPackage(
                    "..core..", "..documents..", "..scoring..", "..decision..", "..notification..", "..audit..")
            .and()
            .resideOutsideOfPackage("..web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..web..")
            .because("домен не знает о web-слое");

    private ArchitectureRules() {}
}
