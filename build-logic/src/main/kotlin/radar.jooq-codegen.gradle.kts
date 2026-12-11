// Gera as classes do jOOQ a partir de src/main/resources/db/migration antes de compilar.
plugins {
    id("radar.java-conventions")
}

val generatedDir = layout.buildDirectory.dir("generated-src/jooq/main")

val generateJooq = tasks.register<radar.JooqCodegenTask>("generateJooq") {
    group = "build"
    description = "Gera o código jOOQ aplicando as migrações Flyway num PostgreSQL descartável."
    migrations = layout.projectDirectory.dir("src/main/resources/db/migration")
    packageName = "br.com.radartricolor.persistence.jooq"
    postgresImage = "postgres:16-alpine"
    outputDirectory = generatedDir
}

sourceSets.named("main") {
    java.srcDir(generateJooq)
}
