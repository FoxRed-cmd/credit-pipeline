package ru.vivt.creditpipeline.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import ru.vivt.creditpipeline.documents.api.DocumentLimits;

/**
 * Правила, которые дополняют границы Maven-модулей: направление зависимостей между
 * Clean-кольцами бизнес-модуля и технические ограничения домена и контракта.
 */
public final class ArchitectureRules {

    public static final ArchRule WEB_MUST_NOT_USE_REPOSITORIES = noClasses()
            .that()
            .resideInAPackage("..adapter.web..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..repository..")
            .because("web-слой обращается к сценариям, а не к репозиториям");

    public static final ArchRule DOMAIN_MUST_NOT_USE_WEB = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..adapter.web..")
            .because("домен не знает о web-слое");

    public static final ArchRule DOMAIN_MUST_NOT_DEPEND_ON_OUTER_LAYERS = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..usecase..", "..adapter..")
            .because("зависимости направлены внутрь: domain не знает о сценариях и адаптерах");

    public static final ArchRule DOMAIN_MUST_NOT_USE_FRAMEWORKS_OR_API_DTOS = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework..", "jakarta..", "org.hibernate..", "ru.vivt.creditpipeline.api..")
            .because("домен должен тестироваться и читаться без Spring, JPA и сгенерированного контракта");

    public static final ArchRule DOMAIN_MUST_NOT_DEPEND_ON_MODULE_CONTRACTS = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..api..")
            .because("домен не зависит от контрактов модулей: ошибки и роли переводят сценарии и адаптеры");

    public static final ArchRule APPLICATION_MUST_NOT_DEPEND_ON_ADAPTERS = noClasses()
            .that()
            .resideInAPackage("..usecase..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..adapter..")
            .because("сценарий общается с внешним миром только через порты");

    public static final ArchRule APPLICATION_MUST_NOT_USE_PERSISTENCE_TECHNOLOGY = noClasses()
            .that()
            .resideInAPackage("..usecase..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("org.springframework.data..", "jakarta.persistence..")
            .because("Specification, Pageable и Sort — детали persistence-адаптера, а не сценария");

    /**
     * Адаптеры независимы: web, persistence, storage, event и security одного или разных
     * модулей не зависят друг от друга, а общаются через usecase-порты. Слайсы по виду
     * адаптера покрывают все пары сразу, а не только web ↔ persistence.
     */
    public static final ArchRule ADAPTERS_MUST_NOT_DEPEND_ON_EACH_OTHER = adaptersMustNotDependOnEachOther();

    /** Пакет опубликованного контракта заявок; листовой Maven-модуль без единой зависимости. */
    public static final String APPLICATIONS_API_PACKAGE = "ru.vivt.creditpipeline.applications.api..";

    public static final ArchRule APPLICATIONS_API_MUST_BE_LEAF = apiMustBeLeaf(APPLICATIONS_API_PACKAGE);

    /** Контракт документов: ошибки и лимиты файла. */
    public static final String DOCUMENTS_API_PACKAGE = "ru.vivt.creditpipeline.documents.api..";

    public static final ArchRule DOCUMENTS_API_MUST_BE_LEAF = documentsApiMustBeLeaf(DOCUMENTS_API_PACKAGE);

    public static final String ACCOUNTS_API_PACKAGE = "ru.vivt.creditpipeline.accounts.api..";

    public static final ArchRule ACCOUNTS_API_MUST_BE_LEAF = apiMustBeLeaf(ACCOUNTS_API_PACKAGE);

    public static final String CLIENTS_API_PACKAGE = "ru.vivt.creditpipeline.clients.api..";

    public static final ArchRule CLIENTS_API_MUST_BE_LEAF = apiMustBeLeaf(CLIENTS_API_PACKAGE);

    public static final String SCORING_API_PACKAGE = "ru.vivt.creditpipeline.scoring.api..";

    public static final ArchRule SCORING_API_MUST_BE_LEAF = apiMustBeLeaf(SCORING_API_PACKAGE);

    public static final String DECISION_API_PACKAGE = "ru.vivt.creditpipeline.decision.api..";

    public static final ArchRule DECISION_API_MUST_BE_LEAF = apiMustBeLeaf(DECISION_API_PACKAGE);

    public static final String AUDIT_API_PACKAGE = "ru.vivt.creditpipeline.audit.api..";

    public static final ArchRule AUDIT_API_MUST_BE_LEAF = apiMustBeLeaf(AUDIT_API_PACKAGE);

    public static final String PIPELINE_API_PACKAGE = "ru.vivt.creditpipeline.pipeline.api..";

    public static final ArchRule PIPELINE_API_MUST_BE_LEAF = apiMustBeLeaf(PIPELINE_API_PACKAGE);

    public static final String IDENTITY_API_PACKAGE = "ru.vivt.creditpipeline.identity.api..";

    public static final ArchRule IDENTITY_API_MUST_BE_LEAF = apiMustBeLeaf(IDENTITY_API_PACKAGE);

    /**
     * У {@code pipeline} нет своего {@code domain}: модуль оркестрирует чужие сценарии.
     * Поэтому ему разрешены только {@code *.api} бизнес-модулей и собственные
     * {@code api}/{@code usecase}/{@code adapter}; чужие domain, usecase и адаптеры закрыты.
     */
    public static final ArchRule PIPELINE_MUST_SEE_ONLY_OTHER_MODULE_APIS =
            pipelineMustSeeOnlyOtherModuleApis("ru.vivt.creditpipeline");

    /** Домен документов: только JDK и shared-kernel. */
    public static final String DOCUMENTS_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.documents.domain..";

    public static final ArchRule DOCUMENTS_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            documentsDomainMustBeFrameworkFree(DOCUMENTS_DOMAIN_PACKAGE);

    public static final String ACCOUNTS_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.accounts.domain..";

    public static final ArchRule ACCOUNTS_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            domainMustBeFrameworkFree(ACCOUNTS_DOMAIN_PACKAGE);

    public static final String CLIENTS_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.clients.domain..";

    public static final ArchRule CLIENTS_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            domainMustBeFrameworkFree(CLIENTS_DOMAIN_PACKAGE);

    public static final String APPLICATIONS_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.applications.domain..";

    public static final ArchRule APPLICATIONS_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            domainMustBeFrameworkFree(APPLICATIONS_DOMAIN_PACKAGE);

    /** Домен уведомлений: только JDK и shared-kernel. */
    public static final String NOTIFICATIONS_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.notifications.domain..";

    public static final ArchRule NOTIFICATIONS_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            domainMustBeFrameworkFree(NOTIFICATIONS_DOMAIN_PACKAGE);

    public static final String SCORING_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.scoring.domain..";

    public static final ArchRule SCORING_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            domainMustBeFrameworkFree(SCORING_DOMAIN_PACKAGE);

    public static final String DECISION_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.decision.domain..";

    public static final ArchRule DECISION_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            domainMustBeFrameworkFree(DECISION_DOMAIN_PACKAGE);

    public static final String AUDIT_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.audit.domain..";

    public static final ArchRule AUDIT_DOMAIN_MUST_BE_FRAMEWORK_FREE = domainMustBeFrameworkFree(AUDIT_DOMAIN_PACKAGE);

    public static final String IDENTITY_DOMAIN_PACKAGE = "ru.vivt.creditpipeline.identity.domain..";

    public static final ArchRule IDENTITY_DOMAIN_MUST_BE_FRAMEWORK_FREE =
            domainMustBeFrameworkFree(IDENTITY_DOMAIN_PACKAGE);

    /**
     * Слушатель уведомлений видит только опубликованный {@code applications-api}: события,
     * read-модели и ошибки. Внутренние кольца заявок для него закрыты.
     */
    public static final String NOTIFICATIONS_EVENT_ADAPTER_PACKAGE =
            "ru.vivt.creditpipeline.notifications.adapter.event..";

    public static final ArchRule NOTIFICATIONS_EVENT_ADAPTER_MUST_NOT_USE_APPLICATIONS_INTERNALS =
            notificationsEventAdapterMustNotUseApplicationsInternals(NOTIFICATIONS_EVENT_ADAPTER_PACKAGE);

    /**
     * Контракт модуля — листовой: только JDK. Spring, JPA, сгенерированные DTO, shared-kernel
     * и собственные внешние слои запрещены; настоящую границу держит Maven, правило её
     * документирует.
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
                        "org.hibernate..",
                        "ru.vivt.creditpipeline.api..",
                        "ru.vivt.creditpipeline.sharedkernel..",
                        "..domain..",
                        "..usecase..",
                        "..adapter..")
                .because("api — листовой контракт: только JDK, без Spring, JPA, сгенерированных DTO и чужих слоёв");
    }

    /** {@code documents-api} — листовой модуль: только JDK, без Spring, JPA и соседних слоёв. */
    public static ArchRule documentsApiMustBeLeaf(String apiPackage) {
        return apiMustBeLeaf(apiPackage);
    }

    /**
     * Домен не знает о Spring, JPA, сгенерированном контракте, контрактах модулей и внешних
     * слоях собственного модуля. {@code shared-kernel} — единственная разрешённая зависимость.
     */
    public static ArchRule domainMustBeFrameworkFree(String domainPackage) {
        return noClasses()
                .that()
                .resideInAPackage(domainPackage)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework..",
                        "jakarta..",
                        "org.hibernate..",
                        "ru.vivt.creditpipeline.api..",
                        "..api..",
                        "..usecase..",
                        "..adapter..",
                        "ru.vivt.creditpipeline.config..")
                .because("домен зависит только от JDK и shared-kernel");
    }

    /** Домен документов не знает о Spring, JPA, сгенерированном контракте и внешних слоях. */
    public static ArchRule documentsDomainMustBeFrameworkFree(String domainPackage) {
        return domainMustBeFrameworkFree(domainPackage);
    }

    /**
     * Event-адаптер уведомлений зависит от {@code applications-api}, но не от его домена,
     * сценариев и адаптеров: межмодульный контракт — единственная разрешённая точка входа.
     */
    public static ArchRule notificationsEventAdapterMustNotUseApplicationsInternals(String eventAdapterPackage) {
        return noClasses()
                .that()
                .resideInAPackage(eventAdapterPackage)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "ru.vivt.creditpipeline.applications.domain..",
                        "ru.vivt.creditpipeline.applications.usecase..",
                        "ru.vivt.creditpipeline.applications.adapter..")
                .because("слушатель уведомлений знает только опубликованный applications-api");
    }

    /**
     * Корни модульных контрактов. В них остаются только {@code package-info} и одиночные
     * публичные константы: модели и порты живут в {@code api.model}/{@code api.port},
     * события — в {@code api.event}, ошибки — в {@code api.error}.
     */
    public static final ArchRule MODULE_API_ROOTS_MUST_CONTAIN_ONLY_CONSTANTS = apiRootsMustContainOnlyConstants(
            "ru.vivt.creditpipeline.accounts.api",
            "ru.vivt.creditpipeline.clients.api",
            "ru.vivt.creditpipeline.applications.api",
            "ru.vivt.creditpipeline.documents.api",
            "ru.vivt.creditpipeline.scoring.api",
            "ru.vivt.creditpipeline.decision.api",
            "ru.vivt.creditpipeline.audit.api",
            "ru.vivt.creditpipeline.pipeline.api",
            "ru.vivt.creditpipeline.identity.api");

    /**
     * Технические классы persistence-адаптера лежат в подпакетах: {@code *Entity} —
     * {@code entity}, {@code *JpaRepository} — {@code repository}, {@code *PersistenceMapper} —
     * {@code mapper}. Реализации портов и генератор остаются в корне адаптера.
     */
    public static final ArchRule PERSISTENCE_ENTITIES_MUST_LIVE_IN_ENTITY_PACKAGE =
            technicalClassesMustResideIn("Entity", "..adapter.persistence.entity");

    public static final ArchRule SPRING_DATA_REPOSITORIES_MUST_LIVE_IN_REPOSITORY_PACKAGE =
            technicalClassesMustResideIn("JpaRepository", "..adapter.persistence.repository");

    public static final ArchRule PERSISTENCE_MAPPERS_MUST_LIVE_IN_MAPPER_PACKAGE =
            technicalClassesMustResideIn("PersistenceMapper", "..adapter.persistence.mapper");

    /** Web-мапперы — в {@code adapter.web.mapper}; контроллеры остаются в корне адаптера. */
    public static final ArchRule WEB_MAPPERS_MUST_LIVE_IN_MAPPER_PACKAGE =
            technicalClassesMustResideIn("WebMapper", "..adapter.web.mapper");

    /** Валидаторы сценариев собраны в {@code usecase.validation}, а не в {@code usecase.service}. */
    public static final ArchRule USECASE_VALIDATORS_MUST_LIVE_IN_VALIDATION_PACKAGE = classes()
            .that()
            .resideInAPackage("..usecase..")
            .and()
            .haveSimpleNameEndingWith("Validator")
            .should()
            .resideInAPackage("..usecase.validation")
            .because("валидаторы входа — отдельный вид класса сценария");

    /**
     * Корень {@code -api} не плоский: модели и порты вынесены в подпакеты, а в корне
     * допустимы только {@code package-info} и одиночные константы вроде
     * {@link DocumentLimits}. Так контракт читается по видам типов, а не одним списком.
     */
    public static ArchRule apiRootsMustContainOnlyConstants(String... apiRoots) {
        return classes()
                .that()
                .resideInAnyPackage(apiRoots)
                .and()
                .doNotHaveSimpleName("package-info")
                .should()
                .beAssignableTo(DocumentLimits.class)
                .because("модели и порты api живут в api.model/api.port; в корне остаются только константы");
    }

    /**
     * Модуль оркестрации видит только опубликованные контракты соседей. Правило
     * параметризовано корнем пакетов, чтобы его падение можно было доказать на фикстурах.
     */
    public static ArchRule pipelineMustSeeOnlyOtherModuleApis(String basePackage) {
        Pattern foreignInternalLayer =
                Pattern.compile(Pattern.quote(basePackage) + "\\.([a-z][a-z0-9]*)\\.(domain|usecase|adapter)(\\..*)?");
        return classes()
                .that()
                .resideInAPackage(basePackage + ".pipeline..")
                .should(new ArchCondition<JavaClass>("видеть только api чужих модулей и собственные слои") {
                    @Override
                    public void check(JavaClass item, ConditionEvents events) {
                        item.getDirectDependenciesFromSelf().forEach(dependency -> {
                            String targetPackage = dependency.getTargetClass().getPackageName();
                            Matcher matcher = foreignInternalLayer.matcher(targetPackage);
                            if (matcher.matches() && !"pipeline".equals(matcher.group(1))) {
                                events.add(SimpleConditionEvent.violated(
                                        dependency,
                                        item.getName() + " зависит от внутреннего слоя чужого модуля "
                                                + targetPackage));
                            }
                        });
                    }
                })
                .because("pipeline оркестрирует чужие сценарии через *.api, а не через их внутренние кольца");
    }

    /** Технические классы адаптера с заданным суффиксом имени должны лежать в своём подпакете. */
    public static ArchRule technicalClassesMustResideIn(String simpleNameSuffix, String packagePattern) {
        return classes()
                .that()
                .resideInAPackage("..adapter..")
                .and()
                .haveSimpleNameEndingWith(simpleNameSuffix)
                .should()
                .resideInAPackage(packagePattern)
                .because("технические классы адаптеров сгруппированы в подпакетах, а не лежат в корне");
    }

    /**
     * Адаптеры одного или разных модулей не зависят друг от друга напрямую. Ключ слайса —
     * первый сегмент после {@code adapter}, поэтому {@code entity}, {@code repository},
     * {@code mapper} и {@code config} остаются частью своего адаптера, а не отдельными видами.
     */
    public static ArchRule adaptersMustNotDependOnEachOther() {
        return slices().matching("..adapter.(*)..")
                .should()
                .notDependOnEachOther()
                .because("адаптеры общаются через usecase-порты, а не друг с другом");
    }

    private ArchitectureRules() {}
}
