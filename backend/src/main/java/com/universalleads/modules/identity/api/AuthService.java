package com.universalleads.modules.identity.api;

import com.universalleads.modules.identity.api.dto.LoginRequest;
import com.universalleads.modules.identity.api.dto.LoginResult;
import com.universalleads.modules.identity.api.dto.RegisterRequest;
import com.universalleads.modules.identity.api.dto.SessionResponse;
import com.universalleads.modules.identity.api.dto.UserResponse;

public interface AuthService {

    UserResponse register(RegisterRequest request);

    LoginResult login(LoginRequest request, String csrfToken);

    void logout();

    SessionResponse currentSession(String csrfToken);
}
