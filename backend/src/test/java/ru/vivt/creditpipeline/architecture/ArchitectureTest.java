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
}
