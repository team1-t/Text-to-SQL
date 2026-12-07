package ru.text2sql.backend;

import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static org.assertj.core.api.Assertions.assertThat;

class BackendArchitectureTests {

    @Test
    void verifiesModuleBoundaries() {
        var modules = ApplicationModules.of(BackendApplication.class);

        assertThat(modules.stream().map(module -> module.getIdentifier().toString()))
                .contains("identity", "chat", "orchestrator", "catalog", "access", "sqlguard", "execution", "audit")
                .doesNotContain("config");
        assertThat(modules.stream()).allSatisfy(module -> {
            var interfaces = module.getNamedInterfaces();
            assertThat(interfaces.getByName("api")).as("%s public API", module.getIdentifier()).isPresent();
            assertThat(interfaces.getUnnamedInterface().asJavaClasses()
                    .filter(type -> type.getModifiers().contains(JavaModifier.PUBLIC)))
                    .as("%s classes exposed outside api", module.getIdentifier())
                    .isEmpty();
        });
        modules.verify();
    }

    @Test
    void verifiesDependenciesBetweenLayers() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackagesOf(BackendApplication.class);

        layeredArchitecture()
                .consideringOnlyDependenciesInLayers()
                .withOptionalLayers(true)
                .layer("API").definedBy("ru.text2sql.backend.*.api..")
                .layer("Controller").definedBy("ru.text2sql.backend.*.controller..")
                .layer("DTO").definedBy("ru.text2sql.backend.*.dto..")
                .layer("Service").definedBy("ru.text2sql.backend.*.service..")
                .layer("Entity").definedBy("ru.text2sql.backend.*.entity..")
                .layer("Repository").definedBy("ru.text2sql.backend.*.repository..")
                .whereLayer("Controller").mayNotBeAccessedByAnyLayer()
                .whereLayer("DTO").mayOnlyBeAccessedByLayers("Controller", "Service")
                .whereLayer("Service").mayOnlyBeAccessedByLayers("Controller")
                .whereLayer("Entity").mayOnlyBeAccessedByLayers("Service", "Repository")
                .whereLayer("Repository").mayOnlyBeAccessedByLayers("Service")
                .check(classes);
    }
}
