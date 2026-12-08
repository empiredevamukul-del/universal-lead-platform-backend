package com.universalleads.modules.leads.api.dto;

public record RotateSecretResponse(String provider, String secret, String webhookUrl) {
}
