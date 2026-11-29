package cm.paie237;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

/**
 * Regles d'architecture executees avec les tests.
 *
 * <p>Chaque regle encode la regle de dependance de {@code docs/architecture.md}. Une
 * violation doit produire un message qui indique quoi faire, pas seulement quoi est
 * interdit.</p>
 */
@AnalyzeClasses(packages = "cm.paie237", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    @ArchTest
    static final ArchRule domain_is_technology_free = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage(
                    "..application..",
                    "..infrastructure..",
                    "..ui..",
                    "..config..",
                    "javafx..",
                    "java.sql..",
                    "javax.sql..",
                    "org.sqlite..",
                    "org.slf4j..")
            .as("domain must stay technology-free: move the adapter behind a domain port");

    @ArchTest
    static final ArchRule application_ignores_adapters = noClasses()
            .that()
            .resideInAPackage("..application..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..infrastructure..", "..ui..", "..config..", "javafx..", "java.sql..", "javax.sql..")
            .as("application must depend only on domain ports and DTOs");

    @ArchTest
    static final ArchRule infrastructure_ignores_application_and_ui = noClasses()
            .that()
            .resideInAPackage("..infrastructure..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..application..", "..ui..")
            .as("infrastructure must implement domain ports, not call use cases or JavaFX");

    @ArchTest
    static final ArchRule ui_does_not_touch_persistence = noClasses()
            .that()
            .resideInAPackage("..ui..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..infrastructure.persistence..", "java.sql..", "javax.sql..")
            .as("ui must use application services and DTOs, never JDBC directly");

    @ArchTest
    static final ArchRule repository_ports_live_in_domain = classes()
            .that()
            .haveSimpleNameEndingWith("Repository")
            .and()
            .areInterfaces()
            .should()
            .resideInAPackage("..domain.repository..")
            .as("repository ports belong to domain.repository");

    @ArchTest
    static final ArchRule domain_repository_package_contains_only_interfaces = classes()
            .that()
            .resideInAPackage("..domain.repository..")
            .should()
            .beInterfaces()
            .as("domain.repository contains ports only; implementations belong to infrastructure");

    @ArchTest
    static final ArchRule jdbc_adapters_live_in_infrastructure = classes()
            .that()
            .haveSimpleNameStartingWith("Jdbc")
            .should()
            .resideInAPackage("..infrastructure.persistence.jdbc..")
            .as("Jdbc* classes are SQLite adapters and belong to infrastructure.persistence.jdbc");

    @ArchTest
    static final ArchRule packages_are_free_of_cycles = slices().matching("cm.paie237.(*)")
            .should()
            .beFreeOfCycles()
            .as("top-level packages must not depend on each other cyclically");
}
