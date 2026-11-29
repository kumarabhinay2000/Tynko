package com.urlshorter.repository;

import com.urlshorter.model.RevokedToken;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, String> {

    int deleteByExpiresAtBefore(Instant cutoff);
}
