package com.citavex.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Reglas de arquitectura en capas. Si alguien hace que el modelo dependa de la interfaz,
 * o que la interfaz hable directamente con SQL, el build falla.
 */
@AnalyzeClasses(packages = "com.citavex", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    @ArchTest
    static final ArchRule el_modelo_no_depende_de_ninguna_capa = noClasses()
            .that().resideInAPackage("..model..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..service..", "..repository..", "..ui..", "..config..");

    @ArchTest
    static final ArchRule los_repositorios_no_conocen_servicios_ni_interfaz = noClasses()
            .that().resideInAPackage("..repository..")
            .should().dependOnClassesThat()
            .resideInAnyPackage("..service..", "..ui..");

    @ArchTest
    static final ArchRule los_servicios_no_conocen_la_interfaz = noClasses()
            .that().resideInAPackage("..service..")
            .should().dependOnClassesThat()
            .resideInAPackage("..ui..");

    @ArchTest
    static final ArchRule la_interfaz_no_usa_jdbc_directamente = noClasses()
            .that().resideInAPackage("..ui..")
            .should().dependOnClassesThat()
            .resideInAPackage("java.sql..");
}
