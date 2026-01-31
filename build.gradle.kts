plugins {
    java
    jacoco
    alias(libs.plugins.spring.boot)
    alias(libs.plugins.spring.dependency.management)
    alias(libs.plugins.spotless)
    alias(libs.plugins.jooq)
}

group = "io.github.myersadamk.quote.iq"
version = "0.0.1-SNAPSHOT"

spotless {
    java {
        palantirJavaFormat()
        toggleOffOn()
        importOrder()
        removeUnusedImports()
        trimTrailingWhitespace()
        endWithNewline()
    }
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

configurations {
    compileOnly {
        extendsFrom(configurations.annotationProcessor.get())
    }
}

repositories {
    mavenCentral()
    maven {
        url = uri("https://repo.spring.io/milestone")
    }
    maven {
        url = uri("https://repo.spring.io/snapshot")
    }
}

dependencies {
    // Core Spring Boot - DI, transactions, core annotations
    implementation("org.springframework.boot:spring-boot-starter")
    implementation("org.springframework.boot:spring-boot-autoconfigure")

    // Web - needed for REST endpoints
    implementation("org.springframework.boot:spring-boot-starter-web")

    // OpenAPI documentation (Swagger UI at /swagger-ui.html)
    implementation(libs.springdoc.openapi.webmvc)

    // GraphQL
    implementation("org.springframework.boot:spring-boot-starter-graphql")

    // Spring JDBC for database access
    implementation("org.springframework.boot:spring-boot-starter-jdbc")

    // JOOQ for type-safe SQL - let Spring Boot manage versions
    implementation("org.springframework.boot:spring-boot-starter-jooq")
    jooqGenerator("org.postgresql:postgresql")

    // Validation
    implementation("org.springframework.boot:spring-boot-starter-validation")

    // Security - OAuth2 Resource Server for JWT validation
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")

    // Database
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    // PostgreSQL driver
    implementation("org.postgresql:postgresql")

    // pgvector JDBC support
    implementation("com.pgvector:pgvector:0.1.6")

    // Spring AI for LLM integration
    implementation(libs.spring.ai.ollama)

    // Jackson CSV for parsing
    implementation(libs.jackson.dataformat.csv)

    // Lombok for boilerplate reduction
    compileOnly(libs.lombok)
    annotationProcessor(libs.lombok)
    testCompileOnly(libs.lombok)
    testAnnotationProcessor(libs.lombok)

    // JetBrains annotations - compileOnly
    compileOnly(libs.jetbrains.annotations)

    // Annotation processors for Spring Boot
    annotationProcessor("org.springframework.boot:spring-boot-configuration-processor")
    annotationProcessor("org.springframework.boot:spring-boot-autoconfigure-processor")

    // Monitoring & Health Checks
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    runtimeOnly("io.micrometer:micrometer-registry-prometheus")

    // Development Tools
    developmentOnly("org.springframework.boot:spring-boot-devtools")

    // Testing - Spring Boot Test
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.assertj:assertj-core")
    testImplementation("org.mockito:mockito-core")
    testImplementation("org.mockito:mockito-junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    // Testing - GraphQL
    testImplementation("org.springframework.graphql:spring-graphql-test")

    // Testing - Testcontainers
    testImplementation("org.testcontainers:testcontainers")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")

    // Logging
    implementation("net.logstash.logback:logstash-logback-encoder:7.4")

    // Caching
    implementation("com.github.ben-manes.caffeine:caffeine")

    // Rate limiting - token bucket algorithm
    implementation("com.bucket4j:bucket4j-core:8.10.1")
}

tasks.withType<Test> {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)

    // Add Mockito as a Java agent for inline mocking support on modern JDKs
    val agentProvider = configurations.testRuntimeClasspath.map { classpath ->
        classpath.filter { it.name.contains("byte-buddy-agent") }
            .singleOrNull()
            ?.absolutePath
    }

    // For the agent, use a provider to make this configuration-cache compatible
    jvmArgumentProviders.add(CommandLineArgumentProvider {
        val agentPath = agentProvider.orNull
        if (agentPath != null) {
            listOf("-javaagent:$agentPath")
        } else {
            emptyList()
        }
    })

    jvmArgs(
        "--add-opens", "java.base/java.nio=ALL-UNNAMED",
        "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
        "-Xshare:off"  // Disable CDS to avoid warning when using Java agents
    )
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required = true
        html.required = true
    }
    classDirectories.setFrom(
        files(classDirectories.files.map {
            fileTree(it) {
                exclude(
                    // Exclude jOOQ generated code
                    "**/domain/data/jooq/**"
                )
            }
        })
    )
}

// This is the runnable module, so enable bootJar
tasks.named<org.springframework.boot.gradle.tasks.bundling.BootJar>("bootJar") {
    enabled = true
}

tasks.named<Jar>("jar") {
    enabled = false
}

// JOOQ Code Generation Configuration
// Note: We provide two approaches:
// 1. generateJooqWithTestcontainers (recommended) - No manual database setup required
// 2. generateJooq (standard) - Requires running PostgreSQL locally

// Custom task: Generate jOOQ using Testcontainers (database-free)
tasks.register<buildsrc.GenerateJooqWithFlyway.Task>("generateJooqWithFlyway") {
    migrationsDirectory.set(layout.projectDirectory.dir("src/main/resources/db/migration"))
    outputDirectory.set(layout.projectDirectory.dir("src/main/generated-jooq"))
}

// Add generated sources to the main source set
sourceSets {
    main {
        java {
            setSrcDirs(listOf("src/main/java", "src/main/generated-jooq"))
        }
    }
}

// Configure task dependencies for JOOQ generation
// This ensures JOOQ classes are generated before compilation
//tasks.named("compileJava") {
//    dependsOn("generateJooq")
//}
//
//tasks.named("compileTestJava") {
//    dependsOn("generateJooq")
//}

tasks.named("compileJava") {
    dependsOn("spotlessApply")
}

tasks.named("compileTestJava") {
    dependsOn("spotlessApply")
}

// Development tasks - dev profile is now default in application.yml
// bootRunDev is kept for explicit invocation but is equivalent to bootRun
tasks.bootRun {
    // Set heap size for LLM operations (labeling can be memory-intensive)
    jvmArgs("-Xmx2g", "-Xms512m")

    // Enable hot reload in development with -Pdev flag
    if (project.hasProperty("dev")) {
        jvmArgs("-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005")
    }
}
