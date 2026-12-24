package com.fiap.mecanica.execucao.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "com.fiap.mecanica.execucao")
class CleanArchitectureTest {

    private static final String BASE_PACKAGE = "com.fiap.mecanica.execucao";

    @ArchTest
    static final ArchRule domain_nao_deve_depender_de_spring_mongo_application_ou_adapter = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".domain..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..",
                    "com.mongodb..",
                    BASE_PACKAGE + ".application..",
                    BASE_PACKAGE + ".adapter..",
                    BASE_PACKAGE + ".infrastructure.."
            );

    @ArchTest
    static final ArchRule application_nao_deve_depender_de_spring_mongo_adapter_ou_infrastructure = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".application..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..",
                    "com.mongodb..",
                    BASE_PACKAGE + ".adapter..",
                    BASE_PACKAGE + ".infrastructure.."
            );

    @ArchTest
    static final ArchRule controllers_devem_depender_apenas_de_port_in = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".adapter.in.web.controller..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    BASE_PACKAGE + ".application.usecase..",
                    BASE_PACKAGE + ".application.port.out..",
                    BASE_PACKAGE + ".adapter.out.."
            );

    @ArchTest
    static final ArchRule adapters_in_nao_devem_depender_de_adapters_out = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".adapter.in..")
            .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + ".adapter.out..");

    @ArchTest
    static final ArchRule adapters_out_nao_devem_depender_de_adapters_in = noClasses()
            .that().resideInAPackage(BASE_PACKAGE + ".adapter.out..")
            .should().dependOnClassesThat().resideInAPackage(BASE_PACKAGE + ".adapter.in..");

    @ArchTest
    static final ArchRule documentos_mongo_devem_residir_apenas_nos_adapters_de_saida = classes()
            .that().areAnnotatedWith(org.springframework.data.mongodb.core.mapping.Document.class)
            .should().resideInAnyPackage(BASE_PACKAGE + ".adapter.out.persistence.mongo.document..",
                    BASE_PACKAGE + ".adapter.out.messaging..");

    @ArchTest
    static final ArchRule rest_controllers_devem_residir_apenas_no_pacote_de_controllers = classes()
            .that().areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
            .should().resideInAPackage(BASE_PACKAGE + ".adapter.in.web.controller..");

    @ArchTest
    static final ArchRule configuracoes_spring_devem_residir_apenas_em_infrastructure_configuration = classes()
            .that().areAnnotatedWith(org.springframework.context.annotation.Configuration.class)
            .should().resideInAPackage(BASE_PACKAGE + ".infrastructure.configuration..");

    @ArchTest
    static final ArchRule pacotes_principais_devem_estar_livres_de_ciclos = SlicesRuleDefinition.slices()
            .matching(BASE_PACKAGE + ".(*)..")
            .should().beFreeOfCycles();
}
