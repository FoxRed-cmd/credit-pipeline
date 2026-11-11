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
            .resideInAnyPackage("..core.error..", "..core.api..", "..applications.api..")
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

    /** Пакет опубликованного контракта заявки; листовой Maven-модуль без единой зависимости. */
    public static final String APPLICATIONS_API_PACKAGE = "ru.vivt.creditpipeline.applications.api..";

    public static final ArchRule APPLICATIONS_API_MUST_BE_LEAF = apiMustBeLeaf(APPLICATIONS_API_PACKAGE);

    /** Контракт документов: ошибки и лимиты файла. */
    public static final String DOCUMENTS_API_PACKAGE = "ru.vivt.creditpipeline.documents.api..";

    public static final ArchRule DOCUMENTS_API_MUST_BE_LEAF = documentsApiMustBeLeaf(DOCUMENTS_API_PACKAGE);

    /** Домен документов: только JDK и shared-kernel. */
    public static final String DOCUMENTS_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.documents.domain..";

    public static final ArchRule DOCUMENTS_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            documentsDomainMustBeFrameworkFree(DOCUMENTS_DOMAIN_PACKAGE);

    /**
     * Контракт модуля — листовой: только JDK. Spring, JPA, сгенерированные DTO и чужие
     * модули запрещены; настоящую границу держит Maven, правило её документирует.
     */
    public static ArchRule apiMustBeLeaf(String apiPackage) {
        return noClasses()
                .that()
                .resideInAPackage(apiPackage)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta..",
                        "ru.vivt.creditpipeline.api.model..",
                        "ru.vivt.creditpipeline.core..",
                        "ru.vivt.creditpipeline.documents..",
                        "ru.vivt.creditpipeline.notification..",
                        "ru.vivt.creditpipeline.config..")
                .because("api — листовой контракт: только JDK, без Spring, JPA, сгенерированных DTO и чужих модулей");
    }

    /** {@code documents-api} — листовой модуль: только JDK, без Spring, JPA и соседних слоёв. */
    public static ArchRule documentsApiMustBeLeaf(String apiPackage) {
        return noClasses()
                .that()
                .resideInAPackage(apiPackage)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta..",
                        "ru.vivt.creditpipeline.api.model..",
                        "ru.vivt.creditpipeline.sharedkernel..",
                        "ru.vivt.creditpipeline.core..",
                        "ru.vivt.creditpipeline.applications..",
                        "ru.vivt.creditpipeline.notification..",
                        "ru.vivt.creditpipeline.config..",
                        "ru.vivt.creditpipeline.documents.domain..",
                        "ru.vivt.creditpipeline.documents.usecase..",
                        "ru.vivt.creditpipeline.documents.adapter..")
                .because("documents-api — листовой контракт: только JDK");
    }

    /**
     * Домен документов не знает о Spring, JPA, сгенерированном контракте и внешних слоях
     * собственного модуля. {@code shared-kernel} — единственная разрешённая зависимость.
     */
    public static ArchRule documentsDomainMustBeFrameworkFree(String domainPackage) {
        return noClasses()
                .that()
                .resideInAPackage(domainPackage)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta..",
                        "ru.vivt.creditpipeline.api.model..",
                        "ru.vivt.creditpipeline.documents.api..",
                        "ru.vivt.creditpipeline.documents.usecase..",
                        "ru.vivt.creditpipeline.documents.adapter..",
                        "ru.vivt.creditpipeline.applications..",
                        "ru.vivt.creditpipeline.config..")
                .because("домен документов зависит только от JDK и shared-kernel");
    }

    private ArchitectureRules() {}
}
