package br.com.radartricolor.api;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(
    packages = "br.com.radartricolor",
    importOptions = ImportOption.DoNotIncludeTests.class)
class ApiArchitectureTest {

  @ArchTest
  static final ArchRule apiNaoChamaFontesExternas =
      noClasses()
          .that()
          .resideInAPackage("br.com.radartricolor.api..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "br.com.radartricolor.integrations..", "br.com.radartricolor.core.collection..")
          .because(
              "a API só lê o que o coletor gravou; uma fonte fora do ar não pode afetar o site");
}
