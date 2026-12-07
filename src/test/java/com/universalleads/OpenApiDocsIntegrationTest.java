package com.universalleads;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiDocsIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired
    private TestRestTemplate restTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void apiDocsDescribeTheSessionAndCsrfFlows() throws Exception {
        String body = restTemplate.getForObject("/api/v1/api-docs", String.class);
        JsonNode docs = objectMapper.readTree(body);

        assertThat(docs.path("info").path("description").asText())
                .contains("ULP_SESSION", "XSRF-TOKEN", "X-XSRF-TOKEN", "GET /api/v1/auth/csrf");

        JsonNode schemes = docs.path("components").path("securitySchemes");
        assertThat(schemes.path("sessionCookie").path("name").asText()).isEqualTo("ULP_SESSION");
        assertThat(schemes.path("sessionCookie").path("in").asText()).isEqualTo("cookie");
        assertThat(schemes.path("csrfToken").path("name").asText()).isEqualTo("X-XSRF-TOKEN");
        assertThat(schemes.path("csrfToken").path("in").asText()).isEqualTo("header");

        assertThat(requiresCsrf(docs, "/api/v1/auth/login")).isTrue();
        assertThat(requiresCsrf(docs, "/api/v1/auth/register")).isTrue();
        assertThat(requiresCsrf(docs, "/api/v1/leads")).isTrue();

        JsonNode leadSecurity = docs.path("paths").path("/api/v1/leads").path("post").path("security");
        assertThat(leadSecurity.isArray() && !leadSecurity.isEmpty()).isTrue();
        leadSecurity.forEach(requirement -> assertThat(requirement.has("csrfToken")).isTrue());
        assertThat(leadSecurity.get(0).has("sessionCookie")).isTrue();

        assertThat(requiresCsrf(docs, "/api/v1/invitations/{token}/accept")).isTrue();
        JsonNode previewSecurity = docs.path("paths").path("/api/v1/invitations/{token}")
                .path("get").path("security");
        assertThat(previewSecurity.isMissingNode() || previewSecurity.isEmpty()).isTrue();
    }

    @Test
    void swaggerUiAttachesTheCsrfCookieAutomatically() {
        String initializer = restTemplate.getForObject(
                "/api/v1/swagger-ui/swagger-initializer.js", String.class);

        assertThat(initializer)
                .contains("requestInterceptor")
                .contains("XSRF-TOKEN")
                .contains("X-XSRF-TOKEN");
    }

    private boolean requiresCsrf(JsonNode docs, String path) {
        JsonNode security = docs.path("paths").path(path).path("post").path("security");
        if (!security.isArray()) {
            return false;
        }
        for (JsonNode requirement : security) {
            if (requirement.has("csrfToken")) {
                return true;
            }
        }
        return false;
    }
}
