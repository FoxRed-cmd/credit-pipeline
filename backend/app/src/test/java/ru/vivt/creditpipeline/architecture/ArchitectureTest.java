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
    static final ArchRule adaptersMustNotDependOnEachOther = ArchitectureRules.ADAPTERS_MUST_NOT_DEPEND_ON_EACH_OTHER;

    @ArchTest
    static final ArchRule accountsApiMustBeLeaf = ArchitectureRules.ACCOUNTS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule clientsApiMustBeLeaf = ArchitectureRules.CLIENTS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule applicationsApiMustBeLeaf = ArchitectureRules.APPLICATIONS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule documentsApiMustBeLeaf = ArchitectureRules.DOCUMENTS_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule scoringApiMustBeLeaf = ArchitectureRules.SCORING_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule decisionApiMustBeLeaf = ArchitectureRules.DECISION_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule auditApiMustBeLeaf = ArchitectureRules.AUDIT_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule pipelineApiMustBeLeaf = ArchitectureRules.PIPELINE_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule identityApiMustBeLeaf = ArchitectureRules.IDENTITY_API_MUST_BE_LEAF;

    @ArchTest
    static final ArchRule pipelineMustSeeOnlyOtherModuleApis =
            ArchitectureRules.PIPELINE_MUST_SEE_ONLY_OTHER_MODULE_APIS;

    @ArchTest
    static final ArchRule moduleApiRootsMustContainOnlyConstants =
            ArchitectureRules.MODULE_API_ROOTS_MUST_CONTAIN_ONLY_CONSTANTS;

    @ArchTest
    static final ArchRule persistenceEntitiesMustLiveInEntityPackage =
            ArchitectureRules.PERSISTENCE_ENTITIES_MUST_LIVE_IN_ENTITY_PACKAGE;

    @ArchTest
    static final ArchRule springDataRepositoriesMustLiveInRepositoryPackage =
            ArchitectureRules.SPRING_DATA_REPOSITORIES_MUST_LIVE_IN_REPOSITORY_PACKAGE;

    @ArchTest
    static final ArchRule persistenceMappersMustLiveInMapperPackage =
            ArchitectureRules.PERSISTENCE_MAPPERS_MUST_LIVE_IN_MAPPER_PACKAGE;

    @ArchTest
    static final ArchRule webMappersMustLiveInMapperPackage = ArchitectureRules.WEB_MAPPERS_MUST_LIVE_IN_MAPPER_PACKAGE;

    @ArchTest
    static final ArchRule usecaseValidatorsMustLiveInValidationPackage =
            ArchitectureRules.USECASE_VALIDATORS_MUST_LIVE_IN_VALIDATION_PACKAGE;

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
    static final ArchRule scoringDomainMustBeFrameworkFree = ArchitectureRules.SCORING_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule decisionDomainMustBeFrameworkFree = ArchitectureRules.DECISION_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule auditDomainMustBeFrameworkFree = ArchitectureRules.AUDIT_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule identityDomainMustBeFrameworkFree = ArchitectureRules.IDENTITY_DOMAIN_MUST_BE_FRAMEWORK_FREE;

    @ArchTest
    static final ArchRule notificationsEventAdapterMustNotUseApplicationsInternals =
            ArchitectureRules.NOTIFICATIONS_EVENT_ADAPTER_MUST_NOT_USE_APPLICATIONS_INTERNALS;
}
