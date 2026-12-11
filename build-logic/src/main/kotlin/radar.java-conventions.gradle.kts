// Convenções de todo módulo Java: toolchain 21, JUnit 5, BOM do Spring Boot e Spotless.
plugins {
    `java-library`
    id("com.diffplug.spotless")
}

val libs = the<org.gradle.api.artifacts.VersionCatalogsExtension>().named("libs")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

dependencies {
    // O BOM do Boot fixa as versões em todos os módulos, inclusive no core (que não usa Spring).
    val bom = platform(libs.findLibrary("spring-boot-bom").get())
    implementation(bom)
    testImplementation(bom)
    annotationProcessor(bom)

    testImplementation("org.junit.jupiter:junit-jupiter")
    testImplementation("org.assertj:assertj-core")
    testImplementation(libs.findLibrary("archunit-junit5").get())
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 21
    options.compilerArgs.addAll(listOf("-parameters", "-Xlint:all,-processing,-serial", "-Werror"))
}

tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    systemProperty("user.timezone", "UTC")
}

spotless {
    java {
        target("src/*/java/**/*.java")
        googleJavaFormat(libs.findVersion("google-java-format").get().requiredVersion)
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}
