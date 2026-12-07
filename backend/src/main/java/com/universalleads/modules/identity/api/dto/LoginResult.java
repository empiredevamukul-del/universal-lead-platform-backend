package com.universalleads.modules.identity.api.dto;

public record LoginResult(SessionResponse session, String rawToken) {
}
