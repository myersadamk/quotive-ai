package buildsrc

import org.flywaydb.core.Flyway
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.jooq.codegen.GenerationTool
import org.jooq.meta.jaxb.Configuration
import org.jooq.meta.jaxb.Database
import org.jooq.meta.jaxb.Generate
import org.jooq.meta.jaxb.Generator
import org.jooq.meta.jaxb.Jdbc
import org.jooq.meta.jaxb.Target
import org.testcontainers.containers.PostgreSQLContainer
import java.io.File
import java.net.URLClassLoader

/**
 * jOOQ code generation using Testcontainers and Flyway migrations.
 * Spins up a temporary PostgreSQL container, runs migrations, generates code, and cleans up.
 *
 * Automatically detects Podman on macOS and runs generation in a subprocess with
 * the correct environment variables (DOCKER_HOST, TESTCONTAINERS_RYUK_DISABLED).
 * No manual configuration or ~/.testcontainers.properties needed.
 */
object GenerateJooqWithFlyway {
    private const val DEFAULT_DB_NAME = "quoteiq"
    private const val DEFAULT_DB_USER = "quoteiq"
    private const val DEFAULT_DB_PASSWORD = "quoteiq_dev"
    private const val PGVECTOR_IMAGE = "pgvector/pgvector:pg16"
    private const val DEFAULT_OUTPUT_DIR = "src/main/generated-jooq"
    private const val MIGRATIONS = "filesystem:src/main/resources/db/migration"

    /**
     * Entry point for subprocess execution.
     * Called via: java -cp <classpath> buildsrc.GenerateJooqWithFlyway <outputDir>
     */
    @JvmStatic
    fun main(args: Array<String>) {
        val outputDir = args.getOrElse(0) { DEFAULT_OUTPUT_DIR }
        println("🐳 Starting jOOQ generation with Testcontainers...")
        generate(outputDir)
        println("✅ jOOQ code generated successfully to: $outputDir")
    }

    /**
     * Generate jOOQ classes from schema using Testcontainers and Flyway migrations.
     *
     * @param outputDirectory Directory to write generated jOOQ code (defaults to src/main/generated-jooq)
     */
    fun generate(outputDirectory: String = DEFAULT_OUTPUT_DIR) {
        val container = PostgreSQLContainer(PGVECTOR_IMAGE).apply {
            withDatabaseName(DEFAULT_DB_NAME)
            withUsername(DEFAULT_DB_USER)
            withPassword(DEFAULT_DB_PASSWORD)
        }

        container.start()

        try {
            runFlyway(container.jdbcUrl, container.username, container.password)
            generateJooq(container.jdbcUrl, container.username, container.password, outputDirectory)
        } finally {
            container.stop()
        }
    }

    private fun generateJooq(url: String, user: String, password: String, outputDirectory: String) {
        GenerationTool.generate(
            Configuration().apply {
                jdbc = Jdbc().withUrl(url).withUser(user).withPassword(password)
                generator = Generator().apply {
                    name = "org.jooq.codegen.DefaultGenerator"
                    database = Database().apply {
                        this.name = "org.jooq.meta.postgres.PostgresDatabase"
                        inputSchema = "public"
                        includes = ".*"
                        excludes = "flyway_schema_history"
                        isIncludePrimaryKeys = true
                        isIncludeUniqueKeys = true
                        isIncludeForeignKeys = false
                        isIncludeIndexes = false
                        isIncludeSequences = false
                        isIncludeRoutines = false
                        isIncludeTriggerRoutines = false
                    }
                    generate = Generate().apply {
                        isRecords = true
                        isImmutablePojos = true
                        isFluentSetters = true
                        isDeprecated = false
                        isDaos = false
                        isRoutines = false
                        isRelations = false
                        isSequences = false
                        isIndexes = false
                        isKeys = false
                        isGlobalObjectReferences = false
                        isComments = false
                    }
                    target = Target().apply {
                        packageName = "io.github.myersadamk.quote.iq.domain.data.jooq"
                        directory = outputDirectory
                    }
                }
            }
        )
    }

    private fun runFlyway(url: String, user: String, password: String) {
        Flyway.configure()
            .dataSource(url, user, password)
            .locations(MIGRATIONS)
            .cleanDisabled(true)
            .load()
            .migrate()
    }

    /**
     * Gradle task that generates jOOQ code using Testcontainers.
     *
     * Runs generation in a subprocess with Podman-compatible environment variables,
     * eliminating the need for manual DOCKER_HOST or ~/.testcontainers.properties setup.
     */
    abstract class Task : DefaultTask() {

        @get:InputDirectory
        abstract val migrationsDirectory: DirectoryProperty

        @get:OutputDirectory
        abstract val outputDirectory: DirectoryProperty

        init {
            group = "jooq"
            description = "Generate jOOQ code using Testcontainers (no manual database setup required)"
        }

        @TaskAction
        fun executeGeneration() {
            val outputDir = outputDirectory.get().asFile.absolutePath

            // Get Podman environment variables (empty if Docker or no Podman)
            val podmanEnv = PodmanSupport.getEnvironment()

            // Get the classpath from the current classloader (includes buildSrc and dependencies)
            val classpath = buildClasspath()

            // Get Java executable
            val javaHome = System.getProperty("java.home")
            val java = File(javaHome, "bin/java").absolutePath

            // Build subprocess command
            val command = listOf(
                java,
                "-cp", classpath,
                "buildsrc.GenerateJooqWithFlyway",
                outputDir
            )

            val process = ProcessBuilder(command)
                .directory(project.projectDir)
                .redirectErrorStream(true)
                .apply {
                    // Add Podman environment variables
                    environment().putAll(podmanEnv)
                }
                .start()

            // Stream output to console
            process.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { println(it) }
            }

            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw RuntimeException("jOOQ generation failed with exit code $exitCode")
            }
        }

        /**
         * Builds the classpath by walking the classloader hierarchy.
         * This captures buildSrc classes and all dependencies.
         */
        private fun buildClasspath(): String {
            val urls = mutableSetOf<String>()

            var classLoader: ClassLoader? = this.javaClass.classLoader
            while (classLoader != null) {
                if (classLoader is URLClassLoader) {
                    classLoader.urLs.forEach { url ->
                        if (url.protocol == "file") {
                            urls.add(File(url.toURI()).absolutePath)
                        }
                    }
                }
                classLoader = classLoader.parent
            }

            return urls.joinToString(File.pathSeparator)
        }
    }
}

