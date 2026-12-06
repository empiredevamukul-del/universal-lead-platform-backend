package com.universalleads.common.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI platformOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Universal Lead Management Platform API")
                        .version("v1")
                        .description("""
                                Versioned REST API for the Universal Lead Management Platform.

                                **Authentication** uses an opaque server-side session cookie (`ULP_SESSION`)
                                issued by `POST /api/v1/auth/login`. Browser clients must send requests with
                                credentials/cookies enabled.

                                **CSRF** protection applies to every state-changing request (`POST`, `PUT`,
                                `PATCH`, `DELETE`), including the public `login` and `register` endpoints.
                                The non-HttpOnly `XSRF-TOKEN` cookie is set automatically on any request;
                                send its raw value in the `X-XSRF-TOKEN` header, or call
                                `GET /api/v1/auth/csrf` and use the returned `token`.

                                **Swagger UI:** call `GET /api/v1/auth/csrf` once (or any other request) to
                                receive the `XSRF-TOKEN` cookie, then use **Authorize** / **Try it out**.
                                The UI attaches the cookie value to `X-XSRF-TOKEN` automatically.

                                **CORS** is enabled for the configured frontend origins with credentials
                                allowed.

                                **Invitations:** `POST /api/v1/members` returns a one-time token (also valid
                                for 72 hours by default). Share it with the invitee, who can open
                                `GET /api/v1/invitations/{token}` without signing in to preview the
                                workspace and role, then accept it after logging in with the invited email.
                                """))
                .components(new Components().addSecuritySchemes("sessionCookie", new SecurityScheme()
                        .type(SecurityScheme.Type.APIKEY)
                        .in(SecurityScheme.In.COOKIE)
                        .name("ULP_SESSION")
                        .description("Opaque server-side session cookie set by POST /api/v1/auth/login. "
                                + "Browser clients must send requests with credentials/cookies enabled."))
                        .addSecuritySchemes("csrfToken", new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-XSRF-TOKEN")
                                .description("Raw value of the XSRF-TOKEN cookie, or the token returned by "
                                        + "GET /api/v1/auth/csrf. Required for POST, PUT, PATCH and DELETE "
                                        + "requests, including login and register.")));
    }

    /**
     * Documents the CSRF header on every state-changing operation so clients can try
     * mutating endpoints from Swagger UI without hand-editing each annotation.
     */
    @Bean
    public OpenApiCustomizer csrfSecurityCustomizer() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, pathItem) -> {
                addCsrfRequirement(pathItem.getPost());
                addCsrfRequirement(pathItem.getPut());
                addCsrfRequirement(pathItem.getPatch());
                addCsrfRequirement(pathItem.getDelete());
            });
        };
    }

    private static void addCsrfRequirement(Operation operation) {
        if (operation == null) {
            return;
        }
        List<SecurityRequirement> security = operation.getSecurity();
        if (security == null || security.isEmpty()) {
            security = new ArrayList<>();
            security.add(new SecurityRequirement().addList("csrfToken"));
            operation.setSecurity(security);
            return;
        }
        // List entries are alternatives (OR); every alternative must also satisfy CSRF (AND).
        for (SecurityRequirement requirement : security) {
            if (!requirement.containsKey("csrfToken")) {
                requirement.addList("csrfToken");
            }
        }
    }
}
