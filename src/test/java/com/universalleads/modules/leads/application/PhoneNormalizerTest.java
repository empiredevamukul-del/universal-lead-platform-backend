package com.universalleads.modules.leads.application;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhoneNormalizerTest {

    @Test
    void addsIndiaCountryCodeToTenDigitNumber() {
        assertThat(PhoneNormalizer.normalize("9594070129")).contains("+919594070129");
        assertThat(PhoneNormalizer.normalize("+91 95940 70129")).contains("+919594070129");
        assertThat(PhoneNormalizer.normalize("919594070129")).contains("+919594070129");
        assertThat(PhoneNormalizer.normalize("(91) 95940-70129")).contains("+919594070129");
    }

    @Test
    void rejectsInvalidNumbers() {
        assertThat(PhoneNormalizer.normalize("12345")).isEmpty();
        assertThat(PhoneNormalizer.normalize("abcdefghij")).isEmpty();
        assertThat(PhoneNormalizer.normalize(null)).isEmpty();
        assertThat(PhoneNormalizer.normalize("")).isEmpty();
    }

    @Test
    void searchSuffixIgnoresFormattingAndCountryCode() {
        assertThat(PhoneNormalizer.searchSuffix("9594070129")).isEqualTo("9594070129");
        assertThat(PhoneNormalizer.searchSuffix("+91 95940 70129")).isEqualTo("9594070129");
        assertThat(PhoneNormalizer.searchSuffix("919594070129")).isEqualTo("9594070129");
        assertThat(PhoneNormalizer.searchSuffix("Ravi")).isNull();
    }

    @Test
    void emailIsLowerCasedAndValidated() {
        assertThat(PhoneNormalizer.normalizeEmail(" Ravi@Example.COM ")).isEqualTo("ravi@example.com");
        assertThat(PhoneNormalizer.isValidEmail("ravi@example.com")).isTrue();
        assertThat(PhoneNormalizer.isValidEmail("not-an-email")).isFalse();
    }
}
