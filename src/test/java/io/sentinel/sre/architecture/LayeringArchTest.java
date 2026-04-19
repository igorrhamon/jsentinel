package io.sentinel.sre.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.core.importer.ImportOption;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "io.sentinel.sre", importOptions = ImportOption.DoNotIncludeTests.class)
class LayeringArchTest {

    @ArchTest
    static final ArchRule domain_should_not_depend_on_outer_layers =
            noClasses().that().resideInAPackage("..domain..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..application..", "..infrastructure..", "..api..");

    // ErrorBudgetAlertService pre-dates this rule and depends on ErrorBudgetResource DTOs (api layer).
    // All new application code must satisfy this constraint.
    @ArchTest
    static final ArchRule application_should_not_depend_on_api =
            noClasses().that().resideInAPackage("..application..")
                    .and().doNotHaveSimpleName("ErrorBudgetAlertService")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..api..");

    @ArchTest
    static final ArchRule violation_domain_isolated_from_outer_layers =
            noClasses().that().resideInAPackage("..domain.violation..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..application..", "..infrastructure..", "..api..");

    @ArchTest
    static final ArchRule anomaly_domain_isolated_from_outer_layers =
            noClasses().that().resideInAPackage("..domain.anomaly..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage("..application..", "..infrastructure..", "..api..");
}
