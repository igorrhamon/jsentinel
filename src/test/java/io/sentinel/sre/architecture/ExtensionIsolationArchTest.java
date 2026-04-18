package io.sentinel.sre.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.core.importer.ImportOption;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "io.sentinel.sre", importOptions = ImportOption.DoNotIncludeTests.class)
class ExtensionIsolationArchTest {

    @ArchTest
    static final ArchRule alert_dispatcher_adapters_should_stay_in_infrastructure =
            classes().that().implement(io.sentinel.sre.application.alert.AlertDispatcher.class)
                    .should().resideInAPackage("..infrastructure.alert..");

    @ArchTest
    static final ArchRule domain_sli_should_not_depend_on_infrastructure =
            noClasses().that().resideInAPackage("..domain.sli..")
                    .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest
    static final ArchRule infrastructure_extensions_should_not_depend_on_api =
            noClasses().that().resideInAPackage("..infrastructure..")
                    .should().dependOnClassesThat().resideInAPackage("..api..");
}
