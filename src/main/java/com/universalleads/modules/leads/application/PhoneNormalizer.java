package com.universalleads.modules.leads.application;

import java.util.Optional;

/**
 * BRD FR-14: strip spaces, dashes and brackets, add +91 when the country code
 * is missing, and store numbers in international format (e.g. +919594070129).
 */
public final class PhoneNormalizer {

    private PhoneNormalizer() {
    }

    public static Optional<String> normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String cleaned = raw.trim()
                .replaceAll("[\\s\\-()]", "");
        if (cleaned.startsWith("00")) {
            cleaned = "+" + cleaned.substring(2);
        }
        String digits = cleaned.startsWith("+") ? cleaned.substring(1) : cleaned;
        if (!digits.chars().allMatch(Character::isDigit) || digits.isEmpty()) {
            return Optional.empty();
        }
        String international;
        if (cleaned.startsWith("+")) {
            international = digits;
        } else if (digits.length() == 10) {
            // Indian mobile without country code.
            if (!Character.toString(digits.charAt(0)).matches("[6-9]")) {
                return Optional.empty();
            }
            international = "91" + digits;
        } else if (digits.length() == 11 && digits.startsWith("0")) {
            String ten = digits.substring(1);
            if (!Character.toString(ten.charAt(0)).matches("[6-9]")) {
                return Optional.empty();
            }
            international = "91" + ten;
        } else {
            international = digits;
        }
        if (international.length() < 10 || international.length() > 15
                || international.startsWith("0")) {
            return Optional.empty();
        }
        return Optional.of("+" + international);
    }

    public static boolean isValid(String raw) {
        return normalize(raw).isPresent();
    }

    /** Digits-only form used for search matching (BRD FR-24). */
    public static String digitsOnly(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (char c : raw.toCharArray()) {
            if (Character.isDigit(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }

    /** Last 10 digits for phone searches of 10+ digits; shorter digit strings are used as-is. */
    public static String searchSuffix(String raw) {
        String digits = digitsOnly(raw);
        if (digits.length() < 4) {
            return null;
        }
        return digits.length() >= 10 ? digits.substring(digits.length() - 10) : digits;
    }

    public static String normalizeEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return raw.trim().toLowerCase(java.util.Locale.ROOT);
    }

    public static boolean isValidEmail(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        return raw.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    }
}
