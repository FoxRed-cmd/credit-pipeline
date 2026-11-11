package ru.vivt.creditpipeline.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "ru.vivt.creditpipeline", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule webMustNotUseRepositories = ArchitectureRules.WEB_MUST_NOT_USE_REPOSITORIES;

    @ArchTest
    static final ArchRule domainMustNotUseWeb = ArchitectureRules.DOMAIN_MUST_NOT_USE_WEB;

    @ArchTest
    static final ArchRule domainMustNotDependOnOuterLayers = ArchitectureRules.DOMAIN_MUST_NOT_DEPEND_ON_OUTER_LAYERS;

    @ArchTest
    static final ArchRule domainMustNotUseFrameworksOrApiDtos =
            ArchitectureRules.DOMAIN_MUST_NOT_USE_FRAMEWORKS_OR_API_DTOS;

    @ArchTest
    static final ArchRule domainMustNotDependOnModuleContracts =
            ArchitectureRules.DOMAIN_MUST_NOT_DEPEND_ON_MODULE_CONTRACTS;

    @ArchTest
    static final ArchRule applicationMustNotDependOnAdapters =
            ArchitectureRules.APPLICATION_MUST_NOT_DEPEND_ON_ADAPTERS;

    @ArchTest
    static final ArchRule applicationMustNotUsePersistenceTechnology =
            ArchitectureRules.APPLICATION_MUST_NOT_USE_PERSISTENCE_TECHNOLOGY;

    @ArchTest
    static final ArchRule webAdapterMustNotUsePersistenceAdapter =
            ArchitectureRules.WEB_ADAPTER_MUST_NOT_USE_PERSISTENCE_ADAPTER;

    @ArchTest
    static final ArchRule persistenceAdapterMustNotUseWebAdapter =
            ArchitectureRules.PERSISTENCE_ADAPTER_MUST_NOT_USE_WEB_ADAPTER;

    @ArchTest
    static final ArchRule accountsApiMustBeLeaf = ArchitectureRules.ACCOUNTS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule clientsApiMustBeLeaf = ArchitectureRules.CLIENTS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule applicationsApiMustBeLeaf = ArchitectureRules.APPLICATIONS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule documentsApiMustBeLeaf = ArchitectureRules.DOCUMENTS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule accountsDomainMustBeFrameworkFree = ArchitectureRules.ACCOUNTS_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule clientsDomainMustBeFrameworkFree = ArchitectureRules.CLIENTS_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule applicationsDomainMustBeFrameworkFree =
            ArchitectureRules.APPLICATIONS_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule documentsDomainMustBeFrameworkFree =
            ArchitectureRules.DOCUMENTS_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule notificationsDomainMustBeFrameworkFree =
            ArchitectureRules.NOTIFICATIONS_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule notificationsEventAdapterMustNotUseApplicationsInternals =
            ArchitectureRules.NOTIFICATIONS_EVENT_ADAPTER_MUST_NOT_USE_APPLICATIONS_INTERNALS;
}
