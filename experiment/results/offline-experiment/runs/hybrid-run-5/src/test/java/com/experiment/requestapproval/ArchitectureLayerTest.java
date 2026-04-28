package com.experiment.requestapproval;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ArchitectureLayerTest {

    private static final String BASE = "com.experiment.requestapproval";

    @Test
    void controllersDoNotTouchRepositories() {
        JavaClasses imported = new ClassFileImporter().importPackages(BASE);
        ArchRule rule = noClasses()
                .that().resideInAPackage("..controller..")
                .should().dependOnClassesThat().resideInAPackage("..repository..");
        rule.check(imported);
    }
}
