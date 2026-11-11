package ru.vivt.creditpipeline.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.lang.ArchRule;

/**
 * Правила, которые дополняют границы Maven-модулей: направление зависимостей между слоями
 * {@code core} и технические ограничения домена.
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

    public static final ArchRule DOMAIN_MUST_NOT_DEPEND_ON_OUTER_LAYERS = noClasses()
            .that()
            .resideInAPackage("..core.domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..core.application..", "..core.adapter..")
            .because("зависимости направлены внутрь: domain не знает о приложении и адаптерах");

    public static final ArchRule DOMAIN_MUST_NOT_USE_FRAMEWORKS_OR_API_DTOS = noClasses()
            .that()
            .resideInAPackage("..core.domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "jakarta.persistence..", "ru.vivt.creditpipeline.api.model..")
            .because("домен должен тестироваться и читаться без Spring, JPA и сгенерированного контракта");

    public static final ArchRule DOMAIN_MUST_NOT_DEPEND_ON_MODULE_CONTRACTS = noClasses()
            .that()
            .resideInAPackage("..core.domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..core.error..", "..core.api..")
            .because("домен не зависит от контрактов модуля: ошибки и роли переводят адаптеры");

    public static final ArchRule APPLICATION_MUST_NOT_DEPEND_ON_ADAPTERS = noClasses()
            .that()
            .resideInAPackage("..core.application..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..core.adapter..")
            .because("приложение общается с внешним миром только через порты");

    public static final ArchRule APPLICATION_MUST_NOT_USE_PERSISTENCE_TECHNOLOGY = noClasses()
            .that()
            .resideInAPackage("..core.application..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.data..", "jakarta.persistence..")
            .because("Specification, Pageable и Sort — детали persistence-адаптера, а не сценария");

    public static final ArchRule WEB_ADAPTER_MUST_NOT_USE_PERSISTENCE_ADAPTER = noClasses()
            .that()
            .resideInAPackage("..core.adapter.in.web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..core.adapter.out.persistence..")
            .because("web-адаптер вызывает входные порты, а не persistence-адаптер");

    public static final ArchRule PERSISTENCE_ADAPTER_MUST_NOT_USE_WEB_ADAPTER = noClasses()
            .that()
            .resideInAPackage("..core.adapter.out.persistence..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..core.adapter.in.web..")
            .because("адаптеры не знают друг о друге");

    private ArchitectureRules() {}
}
