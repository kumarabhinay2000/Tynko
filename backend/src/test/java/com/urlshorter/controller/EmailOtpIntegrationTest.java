package com.urlshorter.controller;

import com.urlshorter.config.RequestIdFilter;
import com.urlshorter.model.EmailOtpToken;
import com.urlshorter.repository.AppUserRepository;
import com.urlshorter.repository.EmailOtpTokenRepository;
import com.urlshorter.service.WebPageScraperService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class EmailOtpIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private EmailOtpTokenRepository otpTokenRepository;

    @Autowired
    private RequestIdFilter requestIdFilter;

    @MockitoBean
    private WebPageScraperService scraperService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(requestIdFilter)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();
        otpTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void completeEmailOtpRegistrationLifecycle() throws Exception {
        // Step 1: Request OTP for new registration
        mockMvc.perform(post("/api/auth/register/request-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "username": "otpuser",
                            "email": "otpuser@example.com",
                            "password": "Password123!"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email", is("otpuser@example.com")))
                .andExpect(jsonPath("$.message", containsString("Verification code sent to otpuser@example.com")));

        // Verify token saved in DB with 6-digit OTP
        EmailOtpToken savedToken = otpTokenRepository
                .findTopByEmailIgnoreCaseOrderByCreatedAtDesc("otpuser@example.com")
                .orElseThrow();
        assertThat(savedToken.getOtp()).matches("^[0-9]{6}$");
        assertThat(savedToken.getUsername()).isEqualTo("otpuser");

        // Step 2: Try invalid OTP code
        mockMvc.perform(post("/api/auth/register/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "email": "otpuser@example.com",
                            "otp": "000000"
                        }
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid verification code")));

        // Step 3: Resend OTP
        mockMvc.perform(post("/api/auth/register/resend-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {
                            "email": "otpuser@example.com"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message", containsString("A new verification code has been sent")));

        EmailOtpToken refreshedToken = otpTokenRepository
                .findTopByEmailIgnoreCaseOrderByCreatedAtDesc("otpuser@example.com")
                .orElseThrow();
        String currentOtp = refreshedToken.getOtp();

        // Step 4: Verify with correct OTP -> Account created & JWT issued
        mockMvc.perform(post("/api/auth/register/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("""
                        {
                            "email": "otpuser@example.com",
                            "otp": "%s"
                        }
                        """, currentOtp)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andExpect(jsonPath("$.user.username", is("otpuser")))
                .andExpect(jsonPath("$.user.email", is("otpuser@example.com")));

        // Verify user exists in repository and token was cleaned up
        assertThat(userRepository.existsByUsernameIgnoreCase("otpuser")).isTrue();
        assertThat(otpTokenRepository.findTopByEmailIgnoreCaseOrderByCreatedAtDesc("otpuser@example.com")).isEmpty();
    }
}
