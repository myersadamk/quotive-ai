plugins {
    `kotlin-dsl`
}

repositories {
    mavenCentral()
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation("org.flywaydb:flyway-core:10.16.0")
    implementation("org.flywaydb:flyway-database-postgresql:10.16.0")
    implementation("org.testcontainers:postgresql:1.20.1")
    implementation("org.jooq:jooq-codegen:3.19.10")
    implementation("org.postgresql:postgresql:42.7.3")

    // Jackson for parsing podman machine inspect JSON output
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.0")

    // Explicitly declare commons-compress to avoid version conflicts with Gradle's internal version
    implementation("org.apache.commons:commons-compress:1.26.0")
}

