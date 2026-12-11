plugins {
    id("radar.spring-boot-app")
}

dependencies {
    implementation(project(":core"))
    implementation(project(":persistence"))
    implementation(project(":integrations"))

    implementation("org.springframework.boot:spring-boot-starter")
    implementation("org.springframework.boot:spring-boot-starter-jooq")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-restclient")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-postgresql")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation(libs.wiremock)
}

tasks.test {
    listOf("RADAR_TEST_JDBC_URL", "RADAR_TEST_DB_USER", "RADAR_TEST_DB_PASSWORD").forEach { name ->
        System.getenv(name)?.let { environment(name, it) }
    }
}
