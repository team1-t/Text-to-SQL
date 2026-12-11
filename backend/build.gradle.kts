plugins {
    java
    id("org.springframework.boot") version "3.5.16"
    id("io.spring.dependency-management") version "1.1.7"
    id("org.openapi.generator") version "7.28.0"
}

group = "ru.team1"
version = "0.1.0-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

// Байт-код совместим с Java 17, пока использование Java 21 не согласовано с наставником
// (docs/requirements/constraints-and-risks.md).
tasks.withType<JavaCompile>().configureEach {
    options.release = 17
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

repositories {
    mavenCentral()
}

val springdocVersion = "2.10.1"
val springModulithVersion = "1.4.14"

dependencyManagement {
    imports {
        mavenBom("org.springframework.modulith:spring-modulith-bom:$springModulithVersion")
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-oauth2-resource-server")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:$springdocVersion")
    implementation("org.springframework.modulith:spring-modulith-api")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.springframework.modulith:spring-modulith-starter-test")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

// Интерфейсы контроллеров и DTO генерируются из контракта (docs/api/backend-api.yaml).
// Контроллеры реализуют интерфейсы, поэтому расхождение с контрактом не компилируется.
val contractFile = layout.projectDirectory.file("../docs/api/backend-api.yaml")
val generatedDir = layout.buildDirectory.dir("generated/openapi")

openApiGenerate {
    generatorName.set("spring")
    inputSpec.set(contractFile.asFile.path)
    outputDir.set(generatedDir.get().asFile.path)
    apiPackage.set("ru.team1.contract.backend.api")
    modelPackage.set("ru.team1.contract.backend.model")
    // Поток SSE возвращается как SseEmitter, а не как DTO события.
    schemaMappings.set(mapOf("RunEvent" to "org.springframework.web.servlet.mvc.method.annotation.SseEmitter"))
    configOptions.set(
        mapOf(
            "interfaceOnly" to "true",
            "useSpringBoot3" to "true",
            "useTags" to "true",
            "skipDefaultInterface" to "false",
            "requestMappingMode" to "api_interface",
            "useBeanValidation" to "true",
            "openApiNullable" to "false",
            "documentationProvider" to "none",
            "annotationLibrary" to "none",
            "useOneOfInterfaces" to "true",
            "dateLibrary" to "java8",
            "sourceFolder" to "src/main/java",
        ),
    )
}

sourceSets {
    main {
        java.srcDir(generatedDir.map { it.dir("src/main/java") })
    }
}

tasks.compileJava {
    dependsOn(tasks.openApiGenerate)
}

// Swagger UI показывает контракт, а не описание, построенное по коду.
tasks.processResources {
    from(contractFile) {
        into("static/openapi")
    }
}

tasks.test {
    useJUnitPlatform()
}

// Публикуется только исполняемый jar.
tasks.jar {
    enabled = false
}
