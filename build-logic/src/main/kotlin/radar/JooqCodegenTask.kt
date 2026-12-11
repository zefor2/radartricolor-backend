package radar

import org.flywaydb.core.Flyway
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.jooq.codegen.GenerationTool
import org.jooq.meta.jaxb.Configuration
import org.jooq.meta.jaxb.Database
import org.jooq.meta.jaxb.ForcedType
import org.jooq.meta.jaxb.Generate
import org.jooq.meta.jaxb.Generator
import org.jooq.meta.jaxb.Jdbc
import org.jooq.meta.jaxb.Target
import org.testcontainers.postgresql.PostgreSQLContainer

/**
 * Gera o código do jOOQ a partir das migrações Flyway.
 *
 * Por padrão sobe um PostgreSQL 16 descartável com Testcontainers (precisa de Docker). Para gerar
 * sem Docker, aponte para um banco vazio com as variáveis JOOQ_CODEGEN_JDBC_URL,
 * JOOQ_CODEGEN_USER e JOOQ_CODEGEN_PASSWORD: o esquema público desse banco é apagado e recriado.
 */
@CacheableTask
abstract class JooqCodegenTask : DefaultTask() {

    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val migrations: DirectoryProperty

    @get:Input
    abstract val packageName: Property<String>

    @get:Input
    abstract val postgresImage: Property<String>

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @get:Internal
    val externalJdbcUrl: String? = System.getenv("JOOQ_CODEGEN_JDBC_URL")

    @TaskAction
    fun generate() {
        val external = externalJdbcUrl
        if (external != null) {
            val user = System.getenv("JOOQ_CODEGEN_USER") ?: "postgres"
            val password = System.getenv("JOOQ_CODEGEN_PASSWORD") ?: ""
            logger.lifecycle("jOOQ: usando banco externo {}", external)
            run(external, user, password, cleanFirst = true)
        } else {
            PostgreSQLContainer(postgresImage.get()).use { pg ->
                pg.start()
                run(pg.jdbcUrl, pg.username, pg.password, cleanFirst = false)
            }
        }
    }

    private fun run(url: String, user: String, password: String, cleanFirst: Boolean) {
        val flyway = Flyway.configure(javaClass.classLoader)
            .dataSource(url, user, password)
            .locations("filesystem:" + migrations.get().asFile.absolutePath)
            .cleanDisabled(!cleanFirst)
            .load()
        if (cleanFirst) flyway.clean()
        flyway.migrate()

        val out = outputDirectory.get().asFile
        out.deleteRecursively()

        GenerationTool.generate(
            Configuration()
                .withJdbc(Jdbc().withDriver("org.postgresql.Driver").withUrl(url).withUser(user).withPassword(password))
                .withGenerator(
                    Generator()
                        .withDatabase(
                            Database()
                                .withName("org.jooq.meta.postgres.PostgresDatabase")
                                .withInputSchema("public")
                                .withExcludes("flyway_schema_history|immutable_unaccent|.*trgm.*|.*similarity.*|unaccent.*|gin_.*|gtrgm_.*|set_limit|show_limit|show_trgm")
                                .withForcedTypes(
                                    ForcedType().withName("INSTANT").withIncludeTypes("(?i)timestamp\\ with\\ time\\ zone"),
                                ),
                        )
                        .withGenerate(
                            Generate()
                                .withIndexes(false)
                                .withRecords(true)
                                .withPojos(false)
                                .withJavaTimeTypes(true)
                                .withFluentSetters(true),
                        )
                        .withTarget(Target().withPackageName(packageName.get()).withDirectory(out.absolutePath)),
                ),
        )
    }
}
