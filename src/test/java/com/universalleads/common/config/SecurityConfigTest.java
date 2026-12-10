package com.universalleads.common.config;

import com.jayway.jsonpath.JsonPath;
import com.universalleads.common.security.SessionResolver;
import com.universalleads.modules.identity.api.AuthController;
import com.universalleads.modules.identity.api.AuthService;
import com.universalleads.modules.identity.api.InvitationController;
import com.universalleads.modules.identity.api.MemberService;
import com.universalleads.modules.identity.api.dto.InvitationPreviewResponse;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.SessionResponse;
import com.universalleads.modules.identity.application.SessionCookieService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class, InvitationController.class})
@Import({SecurityConfig.class, RestAuthenticationEntryPoint.class, RestAccessDeniedHandler.class})
class SecurityConfigTest {

    private static final String ORIGIN = "http://localhost:5173";
    private static final String CSRF_COOKIE = "XSRF-TOKEN";
    private static final String CSRF_HEADER = "X-XSRF-TOKEN";
    private static final String LOGIN_BODY = """
            {"email":"user@example.com","password":"correct-password"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private MemberService memberService;
    @MockitoBean
    private SessionCookieService sessionCookieService;
    @MockitoBean
    private SessionResolver sessionResolver;

    @Test
    void csrfEndpointSetsReadableCookieAndReturnsMatchingToken() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        Cookie cookie = result.getResponse().getCookie(CSRF_COOKIE);
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isFalse();
        assertThat((String) JsonPath.read(result.getResponse().getContentAsString(), "$.token"))
                .isEqualTo(cookie.getValue());
    }

    @Test
    void rawCookieValueIsAcceptedInXsrfHeader() throws Exception {
        Cookie csrfCookie = bootstrapCsrfCookie();
        when(authService.login(any(), anyString())).thenReturn(loginResult());

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfCookie)
                        .header(CSRF_HEADER, csrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("user@example.com"));
    }

    @Test
    void tokenFromCsrfEndpointIsAcceptedInXsrfHeader() throws Exception {
        MvcResult bootstrap = mockMvc.perform(get("/api/v1/auth/csrf")).andReturn();
        Cookie csrfCookie = bootstrap.getResponse().getCookie(CSRF_COOKIE);
        String bodyToken = JsonPath.read(bootstrap.getResponse().getContentAsString(), "$.token");
        when(authService.login(any(), anyString())).thenReturn(loginResult());

        mockMvc.perform(post("/api/v1/auth/login")
                        .cookie(csrfCookie)
                        .header(CSRF_HEADER, bodyToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isOk());
    }

    @Test
    void mutatingRequestWithoutCsrfTokenIsForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(LOGIN_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void corsPreflightFromConfiguredOriginIsAllowed() throws Exception {
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, ORIGIN)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type,x-xsrf-token"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ORIGIN))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")));
    }

    @Test
    void corsRequestFromUnknownOriginIsRejected() throws Exception {
        mockMvc.perform(options("/api/v1/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invitationPreviewIsPublic() throws Exception {
        when(memberService.previewInvitation("invite-token")).thenReturn(new InvitationPreviewResponse(
                UUID.randomUUID(), UUID.randomUUID(), "Acme Realty", "acme-realty",
                "invitee@example.com", "EMPLOYEE", Instant.now().plusSeconds(3600)));

        mockMvc.perform(get("/api/v1/invitations/invite-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceName").value("Acme Realty"))
                .andExpect(jsonPath("$.workspaceSlug").value("acme-realty"))
                .andExpect(jsonPath("$.email").value("invitee@example.com"))
                .andExpect(jsonPath("$.role").value("EMPLOYEE"));
    }

    @Test
    void acceptByLinkRequiresAuthentication() throws Exception {
        Cookie csrfCookie = bootstrapCsrfCookie();

        mockMvc.perform(post("/api/v1/invitations/invite-token/accept")
                        .cookie(csrfCookie)
                        .header(CSRF_HEADER, csrfCookie.getValue()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTHENTICATION_REQUIRED"));
    }

    private Cookie bootstrapCsrfCookie() throws Exception {
        Cookie cookie = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getCookie(CSRF_COOKIE);
        assertThat(cookie).isNotNull();
        return cookie;
    }

    private LoginResult loginResult() {
        SessionResponse session = new SessionResponse(
                UUID.randomUUID(), "user@example.com", "Test User", null, List.of(),
                "csrf-token", Instant.now().plusSeconds(3600), true);
        return new LoginResult(session, "raw-session-token");
    }
}
