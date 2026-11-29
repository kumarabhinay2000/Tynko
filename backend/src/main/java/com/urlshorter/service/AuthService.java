package com.urlshorter.service;

import com.urlshorter.dto.AuthLoginRequest;
import com.urlshorter.dto.AuthRegisterRequest;
import com.urlshorter.dto.AuthResponse;
import com.urlshorter.dto.OtpMessageResponse;
import com.urlshorter.dto.OtpResendRequest;
import com.urlshorter.dto.OtpSendRequest;
import com.urlshorter.dto.OtpVerifyRequest;
import com.urlshorter.dto.UserProfileResponse;
import com.urlshorter.exception.DuplicateUserException;
import com.urlshorter.exception.InvalidOtpException;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.EmailOtpToken;
import com.urlshorter.repository.AppUserRepository;
import com.urlshorter.repository.EmailOtpTokenRepository;
import com.urlshorter.security.JwtService;
import com.urlshorter.security.TokenRevocationService;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final AppUserRepository userRepository;
    private final EmailOtpTokenRepository emailOtpTokenRepository;
    private final EmailOtpService emailOtpService;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final TokenRevocationService tokenRevocationService;
    private final AuditService auditService;
    private final int otpExpirationMinutes;

    public AuthService(
            AppUserRepository userRepository,
            EmailOtpTokenRepository emailOtpTokenRepository,
            EmailOtpService emailOtpService,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            TokenRevocationService tokenRevocationService,
            AuditService auditService,
            @Value("${app.otp.expiration-minutes:10}") int otpExpirationMinutes) {
        this.userRepository = userRepository;
        this.emailOtpTokenRepository = emailOtpTokenRepository;
        this.emailOtpService = emailOtpService;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.tokenRevocationService = tokenRevocationService;
        this.auditService = auditService;
        this.otpExpirationMinutes = otpExpirationMinutes;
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

        emailOtpTokenRepository.deleteByEmailIgnoreCase(email);

        String otp = emailOtpService.generateOtpCode();
        String encodedPassword = passwordEncoder.encode(request.password());
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(otpExpirationMinutes));

        EmailOtpToken token = new EmailOtpToken(email, username, encodedPassword, otp, expiresAt);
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
        EmailOtpToken token = emailOtpTokenRepository.findTopByEmailIgnoreCaseOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new InvalidOtpException("No pending registration found for " + email + ". Please register first."));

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

        EmailOtpToken token = emailOtpTokenRepository.findTopByEmailIgnoreCaseOrderByCreatedAtDesc(email)
                .orElseThrow(() -> new InvalidOtpException("No verification request found for " + email + ". Please register first."));

        if (token.getExpiresAt().isBefore(Instant.now())) {
            emailOtpTokenRepository.deleteByEmailIgnoreCase(email);
            throw new InvalidOtpException("Verification code has expired. Please request a new code.");
        }

        if (!token.getOtp().equals(otp)) {
            log.warn("Invalid OTP entered for email={}", email);
            auditService.record("AUTH_OTP_VERIFY", "FAILURE", null, token.getUsername(),
                    "USER", email, null, "Invalid OTP code");
            throw new InvalidOtpException("Invalid verification code. Please check and try again.");
        }

        if (userRepository.existsByUsernameIgnoreCase(token.getUsername())) {
            emailOtpTokenRepository.deleteByEmailIgnoreCase(email);
            throw new DuplicateUserException("Username is already taken: " + token.getUsername());
        }
        if (userRepository.existsByEmailIgnoreCase(token.getEmail())) {
            emailOtpTokenRepository.deleteByEmailIgnoreCase(email);
            throw new DuplicateUserException("Email is already registered: " + token.getEmail());
        }

        AppUser user = new AppUser(token.getUsername(), token.getEmail(), token.getPasswordHash(), "USER");
        AppUser saved = userRepository.save(user);
        emailOtpTokenRepository.deleteByEmailIgnoreCase(email);

        log.info("OTP verified and registered user id={} username={}", saved.getId(), saved.getUsername());
        auditService.record("AUTH_REGISTER", "SUCCESS", saved.getId(), saved.getUsername(),
                "USER", String.valueOf(saved.getId()), null, "Account registered via OTP verification");

        return buildAuthResponse(saved);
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
