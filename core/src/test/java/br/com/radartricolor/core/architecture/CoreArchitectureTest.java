package br.com.radartricolor.core.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(
    packages = "br.com.radartricolor.core",
    importOptions = ImportOption.DoNotIncludeTests.class)
class CoreArchitectureTest {

  @ArchTest
  static final ArchRule coreSoDependeDoJdk =
      noClasses()
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "org.jooq..",
              "com.rometools..",
              "tools.jackson..",
              "com.fasterxml..",
              "io.github.resilience4j..",
              "jakarta..",
              "org.slf4j..")
          .because("o core é Java puro: domínio e casos de uso não conhecem framework nem banco");

  @ArchTest
  static final ArchRule dominioNaoConheceCasosDeUso =
      noClasses()
          .that()
          .resideInAPackage("..core.content..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage("..core.collection..");
}
