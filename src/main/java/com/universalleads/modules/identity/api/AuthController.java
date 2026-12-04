package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.CsrfResponse;
import com.universalleads.modules.identity.api.dto.LoginRequest;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.RegisterRequest;
import com.universalleads.modules.identity.api.dto.SessionResponse;
import com.universalleads.modules.identity.api.dto.UserResponse;
import com.universalleads.modules.identity.application.SessionCookieService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication", description = "Registration, session login/logout and CSRF bootstrap.")
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final SessionCookieService sessionCookieService;

    public AuthController(AuthService authService, SessionCookieService sessionCookieService) {
        this.authService = authService;
        this.sessionCookieService = sessionCookieService;
    }

    @Operation(summary = "Register an account. No workspace is created until the user creates one.")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(summary = "Log in with email and password; sets the opaque session cookie.")
    @PostMapping("/login")
    public SessionResponse login(@Valid @RequestBody LoginRequest request,
                                 CsrfToken csrfToken,
                                 HttpServletResponse response) {
        LoginResult result = authService.login(request, csrfToken.getToken());
        sessionCookieService.write(response, result.rawToken());
        return result.session();
    }

    @Operation(summary = "Log out and revoke the server-side session.")
    @SecurityRequirement(name = "sessionCookie")
    @SecurityRequirement(name = "csrfToken")
    @DeleteMapping("/logout")
    public void logout(HttpServletResponse response) {
        authService.logout();
        sessionCookieService.clear(response);
    }

    @Operation(summary = "Read the current authenticated session and available workspaces.")
    @SecurityRequirement(name = "sessionCookie")
    @GetMapping("/session")
    public SessionResponse session(CsrfToken csrfToken) {
        return authService.currentSession(csrfToken.getToken());
    }

    @Operation(summary = "Read the CSRF token before making mutating requests.")
    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken csrfToken) {
        return new CsrfResponse(csrfToken.getToken());
    }
}
