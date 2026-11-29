package com.urlshorter.service;

import com.urlshorter.exception.InvalidUrlException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlValidatorTest {

    @Test
    void normalizeAndValidateAcceptsHttpAndHttpsAndRejectsUnsafeSchemes() {
        assertThat(UrlValidator.normalizeAndValidate("  https://example.com/docs?q=1  "))
                .isEqualTo("https://example.com/docs?q=1");
        assertThat(UrlValidator.normalizeAndValidate("http://example.org/path"))
                .isEqualTo("http://example.org/path");

        assertThatThrownBy(() -> UrlValidator.normalizeAndValidate("   "))
                .isInstanceOf(InvalidUrlException.class);
        assertThatThrownBy(() -> UrlValidator.normalizeAndValidate("javascript:alert(1)"))
                .isInstanceOf(InvalidUrlException.class);
        assertThatThrownBy(() -> UrlValidator.normalizeAndValidate("ftp://files.example.com/a.zip"))
                .isInstanceOf(InvalidUrlException.class);
        assertThatThrownBy(() -> UrlValidator.normalizeAndValidate("https:///missing-host"))
                .isInstanceOf(InvalidUrlException.class);
        assertThatThrownBy(() -> UrlValidator.normalizeAndValidate("not a url"))
                .isInstanceOf(InvalidUrlException.class);
    }

    @Test
    void isPublicFetchTargetBlocksLoopbackPrivateLinkLocalAndAllowsPublicIp() {
        assertThat(UrlValidator.isPublicFetchTarget("http://localhost:8080/actuator")).isFalse();
        assertThat(UrlValidator.isPublicFetchTarget("http://127.0.0.1:8080/admin")).isFalse();
        assertThat(UrlValidator.isPublicFetchTarget("http://10.0.0.1/internal")).isFalse();
        assertThat(UrlValidator.isPublicFetchTarget("http://192.168.1.50/router")).isFalse();
        assertThat(UrlValidator.isPublicFetchTarget("http://172.16.0.12/service")).isFalse();
        assertThat(UrlValidator.isPublicFetchTarget("http://169.254.169.254/latest/meta-data/")).isFalse();
        assertThat(UrlValidator.isPublicFetchTarget("http://[::1]/secret")).isFalse();
        assertThat(UrlValidator.isPublicFetchTarget("http://0.0.0.0/")).isFalse();

        assertThat(UrlValidator.isPublicFetchTarget("https://93.184.216.34/page")).isTrue();
    }
}
