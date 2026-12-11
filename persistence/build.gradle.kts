plugins {
    id("radar.java-conventions")
    id("radar.jooq-codegen")
}

dependencies {
    api(project(":core"))
    api("org.jooq:jooq")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("tools.jackson.core:jackson-databind")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.postgresql:postgresql")
}

tasks.test {
    // Sem Docker, os testes podem usar um PostgreSQL já existente (o esquema é apagado e recriado).
    listOf("RADAR_TEST_JDBC_URL", "RADAR_TEST_DB_USER", "RADAR_TEST_DB_PASSWORD").forEach { name ->
        System.getenv(name)?.let { environment(name, it) }
    }
}
