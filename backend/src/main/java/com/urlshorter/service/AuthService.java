package com.urlshorter.service;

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
import com.urlshorter.exception.DuplicateUserException;
import com.urlshorter.exception.GoogleAuthException;
import com.urlshorter.exception.InvalidOtpException;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.EmailOtpToken;
import com.urlshorter.repository.AppUserRepository;
import com.urlshorter.repository.EmailOtpTokenRepository;
import com.urlshorter.security.JwtService;
import com.urlshorter.security.TokenRevocationService;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String PURPOSE_REGISTER = "REGISTER";
    private static final String PURPOSE_PASSWORD_RESET = "PASSWORD_RESET";

    private final AppUserRepository userRepository;
    private final EmailOtpTokenRepository emailOtpTokenRepository;
    private final EmailOtpService emailOtpService;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;
    private final AuditService auditService;
    private final int otpExpirationMinutes;
    private final String googleClientId;

    public AuthService(
            AppUserRepository userRepository,
            EmailOtpTokenRepository emailOtpTokenRepository,
            EmailOtpService emailOtpService,
            GoogleTokenVerifier googleTokenVerifier,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            TokenRevocationService tokenRevocationService,
            AuditService auditService,
            @Value("${app.otp.expiration-minutes:10}") int otpExpirationMinutes,
            @Value("${app.security.google-client-id:}") String googleClientId) {
        this.userRepository = userRepository;
        this.emailOtpTokenRepository = emailOtpTokenRepository;
        this.emailOtpService = emailOtpService;
        this.googleTokenVerifier = googleTokenVerifier;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenRevocationService = tokenRevocationService;
        this.auditService = auditService;
        this.otpExpirationMinutes = otpExpirationMinutes;
        this.googleClientId = googleClientId == null ? "" : googleClientId.trim();
    }

    @Transactional
    public OtpMessageResponse requestRegistrationOtp(OtpSendRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            log.warn("Registration OTP rejected: duplicate username={}", username);
            auditService.record("AUTH_REGISTER", "REJECTED", null, username,
                    "USER", username, null, "Duplicate username");
            throw new DuplicateUserException("Username is already taken: " + username);
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.warn("Registration OTP rejected: duplicate email={}", email);
            auditService.record("AUTH_REGISTER", "REJECTED", null, username,
                    "USER", email, null, "Duplicate email");
            throw new DuplicateUserException("Email is already registered: " + email);
        }

        emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_REGISTER);

        String otp = emailOtpService.generateOtpCode();
        String encodedPassword = passwordEncoder.encode(request.password());
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(otpExpirationMinutes));

        EmailOtpToken token = new EmailOtpToken(
                email, username, encodedPassword, otp, expiresAt, PURPOSE_REGISTER);
        emailOtpTokenRepository.save(token);

        emailOtpService.sendVerificationOtp(email, otp, otpExpirationMinutes);

        log.info("Registration OTP generated and dispatched for email={}", email);
        auditService.record("AUTH_OTP_REQUEST", "SUCCESS", null, username,
                "USER", email, null, "Registration OTP dispatched");

        return new OtpMessageResponse("Verification code sent to " + email, email);
    }

    @Transactional
    public OtpMessageResponse resendRegistrationOtp(OtpResendRequest request) {
        String email = request.email().trim().toLowerCase();
        EmailOtpToken token = emailOtpTokenRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(email, PURPOSE_REGISTER)
                .orElseThrow(() -> new InvalidOtpException(
                        "No pending registration found for " + email + ". Please register first."));

        String newOtp = emailOtpService.generateOtpCode();
        token.setOtp(newOtp);
        token.setExpiresAt(Instant.now().plus(Duration.ofMinutes(otpExpirationMinutes)));
        emailOtpTokenRepository.save(token);

        emailOtpService.sendVerificationOtp(email, newOtp, otpExpirationMinutes);

        log.info("Registration OTP refreshed for email={}", email);
        auditService.record("AUTH_OTP_RESEND", "SUCCESS", null, token.getUsername(),
                "USER", email, null, "Registration OTP resent");

        return new OtpMessageResponse("A new verification code has been sent to " + email, email);
    }

    @Transactional
    public AuthResponse verifyRegistrationOtp(OtpVerifyRequest request) {
        String email = request.email().trim().toLowerCase();
        String otp = request.otp().trim();

        EmailOtpToken token = emailOtpTokenRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(email, PURPOSE_REGISTER)
                .orElseThrow(() -> new InvalidOtpException(
                        "No verification request found for " + email + ". Please register first."));

        if (token.getExpiresAt().isBefore(Instant.now())) {
            emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_REGISTER);
            throw new InvalidOtpException("Verification code has expired. Please request a new code.");
        }

        if (!token.getOtp().equals(otp)) {
            log.warn("Invalid OTP entered for email={}", email);
            auditService.record("AUTH_OTP_VERIFY", "FAILURE", null, token.getUsername(),
                    "USER", email, null, "Invalid OTP code");
            throw new InvalidOtpException("Invalid verification code. Please check and try again.");
        }

        if (userRepository.existsByUsernameIgnoreCase(token.getUsername())) {
            emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_REGISTER);
            throw new DuplicateUserException("Username is already taken: " + token.getUsername());
        }
        if (userRepository.existsByEmailIgnoreCase(token.getEmail())) {
            emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_REGISTER);
            throw new DuplicateUserException("Email is already registered: " + token.getEmail());
        }

        AppUser user = new AppUser(token.getUsername(), token.getEmail(), token.getPasswordHash(), "USER");
        AppUser saved = userRepository.save(user);
        emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_REGISTER);

        log.info("OTP verified and registered user id={} username={}", saved.getId(), saved.getUsername());
        auditService.record("AUTH_REGISTER", "SUCCESS", saved.getId(), saved.getUsername(),
                "USER", String.valueOf(saved.getId()), null, "Account registered via OTP verification");

        return buildAuthResponse(saved);
    }

    @Transactional
    public OtpMessageResponse requestPasswordResetOtp(ForgotPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        Optional<AppUser> existingUser = userRepository.findByEmailIgnoreCase(email);

        if (existingUser.isPresent()) {
            AppUser user = existingUser.get();
            emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_PASSWORD_RESET);

            String otp = emailOtpService.generateOtpCode();
            Instant expiresAt = Instant.now().plus(Duration.ofMinutes(otpExpirationMinutes));
            EmailOtpToken token = new EmailOtpToken(
                    email, user.getUsername(), "", otp, expiresAt, PURPOSE_PASSWORD_RESET);
            emailOtpTokenRepository.save(token);

            emailOtpService.sendPasswordResetOtp(email, otp, otpExpirationMinutes);
            log.info("Password reset OTP dispatched for user id={} email={}", user.getId(), email);
            auditService.record("AUTH_PASSWORD_RESET_REQUEST", "SUCCESS", user.getId(), user.getUsername(),
                    "USER", String.valueOf(user.getId()), null, "Password reset OTP dispatched");
        } else {
            log.info("Password reset requested for unknown email={}", email);
        }

        return new OtpMessageResponse(
                "If an account exists for " + email + ", a 6-digit password reset code has been sent.",
                email);
    }

    @Transactional
    public OtpMessageResponse resetPasswordWithOtp(ResetPasswordRequest request) {
        String email = request.email().trim().toLowerCase();
        String otp = request.otp().trim();

        EmailOtpToken token = emailOtpTokenRepository
                .findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(email, PURPOSE_PASSWORD_RESET)
                .orElseThrow(() -> new InvalidOtpException(
                        "No active password reset request found for " + email + ". Please request a new code."));

        if (token.getExpiresAt().isBefore(Instant.now())) {
            emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_PASSWORD_RESET);
            throw new InvalidOtpException("Reset code has expired. Please request a new code.");
        }

        if (!token.getOtp().equals(otp)) {
            log.warn("Invalid password reset OTP entered for email={}", email);
            auditService.record("AUTH_PASSWORD_RESET", "FAILURE", null, token.getUsername(),
                    "USER", email, null, "Invalid password reset OTP");
            throw new InvalidOtpException("Invalid verification code. Please check and try again.");
        }

        AppUser user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new InvalidOtpException("No account found for " + email + "."));

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        emailOtpTokenRepository.deleteByEmailIgnoreCaseAndPurpose(email, PURPOSE_PASSWORD_RESET);

        log.info("Password reset completed for user id={} username={}", user.getId(), user.getUsername());
        auditService.record("AUTH_PASSWORD_RESET", "SUCCESS", user.getId(), user.getUsername(),
                "USER", String.valueOf(user.getId()), null, "Password updated via email OTP");

        return new OtpMessageResponse(
                "Password reset successfully. You can now sign in with your new password.",
                email);
    }

    @Transactional
    public AuthResponse loginWithGoogle(GoogleAuthRequest request) {
        if (googleClientId.isEmpty()) {
            throw new GoogleAuthException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Google Sign-In is not configured on the server. Add GOOGLE_CLIENT_ID in .env to enable it.");
        }

        GoogleUserInfo googleUser = googleTokenVerifier.verify(request.idToken(), googleClientId);

        Optional<AppUser> bySub = userRepository.findByGoogleSub(googleUser.sub());
        AppUser user;
        if (bySub.isPresent()) {
            user = bySub.get();
        } else {
            Optional<AppUser> byEmail = userRepository.findByEmailIgnoreCase(googleUser.email());
            if (byEmail.isPresent()) {
                user = byEmail.get();
                if (user.getGoogleSub() == null || user.getGoogleSub().isBlank()) {
                    user.setGoogleSub(googleUser.sub());
                    user = userRepository.save(user);
                }
            } else {
                String uniqueUsername = deriveUniqueUsername(googleUser.name(), googleUser.email());
                String randomPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
                user = userRepository.save(new AppUser(
                        uniqueUsername,
                        googleUser.email(),
                        randomPasswordHash,
                        "USER",
                        "GOOGLE",
                        googleUser.sub()));
            }
        }

        log.info("Google sign-in succeeded id={} username={}", user.getId(), user.getUsername());
        auditService.record("AUTH_GOOGLE_LOGIN", "SUCCESS", user.getId(), user.getUsername(),
                "USER", String.valueOf(user.getId()), null, "Authenticated via Google");
        return buildAuthResponse(user);
    }

    private String deriveUniqueUsername(String displayName, String email) {
        String raw = (displayName != null && !displayName.isBlank())
                ? displayName
                : email.substring(0, Math.max(1, email.indexOf('@')));
        String cleaned = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "_");
        cleaned = cleaned.replaceAll("^_+|_+$", "");
        if (cleaned.length() < 3) {
            cleaned = "user_" + cleaned;
        }
        String base = cleaned.length() > 48 ? cleaned.substring(0, 48) : cleaned;
        String candidate = base;
        int suffix = 1;
        while (userRepository.existsByUsernameIgnoreCase(candidate)) {
            candidate = base + "_" + suffix++;
        }
        return candidate;
    }

    @Transactional
    public AuthResponse register(AuthRegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            log.warn("Registration rejected: duplicate username={}", username);
            auditService.record("AUTH_REGISTER", "REJECTED", null, username,
                    "USER", username, null, "Duplicate username");
            throw new DuplicateUserException("Username is already taken: " + username);
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            log.warn("Registration rejected: duplicate email={}", email);
            auditService.record("AUTH_REGISTER", "REJECTED", null, username,
                    "USER", email, null, "Duplicate email");
            throw new DuplicateUserException("Email is already registered: " + email);
        }

        AppUser user = new AppUser(username, email, passwordEncoder.encode(request.password()), "USER");
        AppUser saved = userRepository.save(user);
        log.info("Registered user id={} username={}", saved.getId(), saved.getUsername());
        auditService.record("AUTH_REGISTER", "SUCCESS", saved.getId(), saved.getUsername(),
                "USER", String.valueOf(saved.getId()), null, "Account registered");
        return buildAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(AuthLoginRequest request) {
        String loginId = request.usernameOrEmail().trim();
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginId, request.password())
            );
        } catch (AuthenticationException ex) {
            log.warn("Authentication failed for loginId={}", loginId);
            auditService.record("AUTH_LOGIN", "FAILURE", null, loginId,
                    "USER", loginId, null, "Invalid credentials");
            throw ex;
        }

        AppUser user = userRepository.findByUsernameIgnoreCase(loginId)
                .or(() -> userRepository.findByEmailIgnoreCase(loginId))
                .orElseThrow();

        log.info("User signed in id={} username={}", user.getId(), user.getUsername());
        auditService.record("AUTH_LOGIN", "SUCCESS", user.getId(), user.getUsername(),
                "USER", String.valueOf(user.getId()), null, "JWT issued");
        return buildAuthResponse(user);
    }

    public UserProfileResponse toProfile(AppUser user) {
        return new UserProfileResponse(user.getId(), user.getUsername(), user.getEmail(), user.getRole());
    }

    public void logout(String authorizationHeader, AppUser currentUser) {
        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ")) {
            String token = authorizationHeader.substring(7).trim();
            if (!token.isEmpty()) {
                tokenRevocationService.revoke(jwtService.extractJti(token), jwtService.extractExpiration(token));
            }
        }
        log.info("User logged out id={} username={}", currentUser.getId(), currentUser.getUsername());
        auditService.record("AUTH_LOGOUT", "SUCCESS", currentUser.getId(), currentUser.getUsername(),
                "USER", String.valueOf(currentUser.getId()), null, "Session token revoked");
    }

    private AuthResponse buildAuthResponse(AppUser user) {
        String token = jwtService.generateToken(user);
        return new AuthResponse(token, "Bearer", jwtService.getExpirationMs(), toProfile(user));
    }
}
