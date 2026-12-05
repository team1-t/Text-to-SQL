package ru.team1.text2sql;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

/**
 * Каждая операция контракта backend-api.yaml должна иметь обработчик: реализованная операция или ответ 501
 * из сгенерированного интерфейса. Операция, добавленная в контракт без контроллера, приводит к падению теста.
 */
class ContractCoverageTest extends IntegrationTest {

    private static final Set<String> METHODS = Set.of("get", "post", "put", "patch", "delete");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping handlerMapping;

    @Test
    @SuppressWarnings("unchecked")
    void everyContractOperationHasHandler() throws Exception {
        Map<String, Object> contract;
        try (InputStream in = new ClassPathResource("static/openapi/backend-api.yaml").getInputStream()) {
            contract = new Yaml().load(in);
        }
        Map<String, Map<String, Object>> paths = (Map<String, Map<String, Object>>) contract.get("paths");

        List<String> operations = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        paths.forEach((path, item) -> item.forEach((method, operation) -> {
            if (!METHODS.contains(method)) {
                return;
            }
            String uri = "/api/v1" + path.replaceAll("\\{[^}]+}", "1");
            MockHttpServletRequest request = new MockHttpServletRequest(method.toUpperCase(), uri);
            if (((Map<String, Object>) operation).containsKey("requestBody")) {
                request.setContentType(MediaType.APPLICATION_JSON_VALUE);
            }
            operations.add(method + " " + path);
            try {
                if (handlerMapping.getHandler(request) == null) {
                    missing.add(method.toUpperCase() + " " + path);
                }
            } catch (Exception e) {
                missing.add(method.toUpperCase() + " " + path + " (" + e.getClass().getSimpleName() + ")");
            }
        }));

        assertThat(operations).hasSizeGreaterThan(50);
        assertThat(missing).as("операции контракта без обработчика").isEmpty();
    }
}
