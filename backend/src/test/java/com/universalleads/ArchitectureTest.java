package com.universalleads;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition;
import org.junit.jupiter.api.Test;

class ArchitectureTest {

    private final JavaClasses classes = new ClassFileImporter().importPackages("com.universalleads");

    @Test
    void controllersLiveOnlyInApiPackages() {
        ArchRuleDefinition.classes()
                .that().haveNameMatching(".*Controller")
                .should().resideInAPackage("..api..")
                .check(classes);
    }

    @Test
    void repositoriesLiveOnlyInInfrastructurePackages() {
        ArchRuleDefinition.classes()
                .that().haveNameMatching(".*Repository")
                .should().resideInAPackage("..infrastructure..")
                .check(classes);
    }

    @Test
    void authorizationDoesNotReachIntoIdentityPersistence() {
        ArchRuleDefinition.noClasses()
                .that().resideInAPackage("..modules.authorization..")
                .should().accessClassesThat().resideInAPackage("..modules.identity.infrastructure..")
                .check(classes);
    }
}
