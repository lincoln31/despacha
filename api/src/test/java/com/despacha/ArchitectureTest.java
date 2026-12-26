package com.despacha;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.despacha", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domainIsPlainJava = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat()
            .resideOutsideOfPackages("java..", "com.despacha.domain..");

    @ArchTest
    static final ArchRule applicationOnlyKnowsDomain = noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat()
            .resideOutsideOfPackages(
                    "java..",
                    "com.despacha.domain..",
                    "com.despacha.application..",
                    "org.springframework.transaction.annotation..");
}
