package com.urlshorter.repository;

import com.urlshorter.model.EmailOtpToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmailOtpTokenRepository extends JpaRepository<EmailOtpToken, Long> {

    Optional<EmailOtpToken> findTopByEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    Optional<EmailOtpToken> findTopByEmailIgnoreCaseAndPurposeOrderByCreatedAtDesc(String email, String purpose);

    void deleteByEmailIgnoreCase(String email);

    void deleteByEmailIgnoreCaseAndPurpose(String email, String purpose);

    void deleteByExpiresAtBefore(Instant now);
}
