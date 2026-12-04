package com.urlshorter.controller;

import com.urlshorter.dto.AuthLoginRequest;
import com.urlshorter.dto.AuthRegisterRequest;
import com.urlshorter.dto.AuthResponse;
import com.urlshorter.dto.ForgotPasswordRequest;
import com.urlshorter.dto.GoogleAuthRequest;
import com.urlshorter.dto.OtpMessageResponse;
import com.urlshorter.dto.OtpResendRequest;
import com.urlshorter.dto.OtpSendRequest;
import com.urlshorter.dto.OtpVerifyRequest;
import com.urlshorter.dto.ResetPasswordRequest;
import com.urlshorter.dto.UserProfileResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.service.AuthService;
import com.urlshorter.service.CurrentUserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUserService currentUserService;

    public AuthController(AuthService authService, CurrentUserService currentUserService) {
        this.authService = authService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/register/request-otp")
    public ResponseEntity<OtpMessageResponse> requestOtp(@Valid @RequestBody OtpSendRequest request) {
        return ResponseEntity.ok(authService.requestRegistrationOtp(request));
    }

    @PostMapping("/register/verify-otp")
    public ResponseEntity<AuthResponse> verifyOtp(@Valid @RequestBody OtpVerifyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.verifyRegistrationOtp(request));
    }

    @PostMapping("/register/resend-otp")
    public ResponseEntity<OtpMessageResponse> resendOtp(@Valid @RequestBody OtpResendRequest request) {
        return ResponseEntity.ok(authService.resendRegistrationOtp(request));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody AuthRegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthLoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/google")
    public AuthResponse googleLogin(@Valid @RequestBody GoogleAuthRequest request) {
        return authService.loginWithGoogle(request);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<OtpMessageResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return ResponseEntity.ok(authService.requestPasswordResetOtp(request));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<OtpMessageResponse> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return ResponseEntity.ok(authService.resetPasswordWithOtp(request));
    }

    @PostMapping("/logout")
    @SecurityRequirement(name = "bearerAuth")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        AppUser user = currentUserService.requireCurrentUser();
        authService.logout(request.getHeader("Authorization"), user);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @SecurityRequirement(name = "bearerAuth")
    public UserProfileResponse currentUser() {
        AppUser user = currentUserService.requireCurrentUser();
        return authService.toProfile(user);
    }
}
