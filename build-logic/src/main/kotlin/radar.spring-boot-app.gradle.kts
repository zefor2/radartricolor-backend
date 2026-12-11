// Convenções dos executáveis (collector-app e api-app).
plugins {
    id("radar.java-conventions")
    id("org.springframework.boot")
}

tasks.named<org.springframework.boot.gradle.tasks.run.BootRun>("bootRun") {
    // Perfil local por padrão ao rodar com ./gradlew :<app>:bootRun
    systemProperty("spring.profiles.active", System.getProperty("spring.profiles.active") ?: "local")
}

val libs = the<org.gradle.api.artifacts.VersionCatalogsExtension>().named("libs")

dependencies {
    "developmentOnly"(platform(libs.findLibrary("spring-boot-bom").get()))
}
