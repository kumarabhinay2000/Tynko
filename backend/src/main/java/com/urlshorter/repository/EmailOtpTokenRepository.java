package com.urlshorter.repository;

import com.urlshorter.model.EmailOtpToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface EmailOtpTokenRepository extends JpaRepository<EmailOtpToken, Long> {

    Optional<EmailOtpToken> findTopByEmailIgnoreCaseOrderByCreatedAtDesc(String email);

    void deleteByEmailIgnoreCase(String email);

    void deleteByExpiresAtBefore(Instant now);
}
