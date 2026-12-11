plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.spring.boot.gradle.plugin)
    implementation(libs.spotless.gradle.plugin)

    // Geração do jOOQ: sobe um PostgreSQL (Testcontainers ou JDBC externo), aplica o Flyway e gera as classes.
    implementation(libs.jooq.codegen)
    implementation(libs.jooq.meta)
    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)
    implementation(libs.postgresql)
    implementation(libs.testcontainers.postgresql)
}
