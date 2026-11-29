package com.urlshorter.repository;

import com.urlshorter.model.ShortUrl;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShortUrlRepository extends JpaRepository<ShortUrl, Long> {

    Optional<ShortUrl> findByShortCode(String shortCode);

    boolean existsByShortCode(String shortCode);

    Page<ShortUrl> findAllByOwnerIdOrderByCreatedAtDescIdDesc(Long ownerId, Pageable pageable);

    List<ShortUrl> findByOwnerIdAndShortCodeIn(Long ownerId, Collection<String> shortCodes);

    List<ShortUrl> findTop10ByOwnerIdOrderByClickCountDescCreatedAtDesc(Long ownerId);

    List<ShortUrl> findAllByExpiresAtBefore(Instant cutoff);

    @Modifying
    @Query("UPDATE ShortUrl s SET s.clickCount = s.clickCount + 1 WHERE s.shortCode = :shortCode")
    int incrementClickCount(@Param("shortCode") String shortCode);

    @Query("""
            SELECT s FROM ShortUrl s
            WHERE s.owner.id = :ownerId
              AND (LOWER(s.shortCode) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(s.originalUrl) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.title, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.summary, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.category, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.tags, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    Page<ShortUrl> searchPagedByOwnerAndKeyword(
            @Param("ownerId") Long ownerId,
            @Param("q") String query,
            Pageable pageable);

    @Query("""
            SELECT s FROM ShortUrl s
            WHERE s.owner.id = :ownerId
              AND (LOWER(s.originalUrl) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.title, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.summary, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.category, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(s.tags, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY s.createdAt DESC
            """)
    List<ShortUrl> searchByOwnerAndKeyword(@Param("ownerId") Long ownerId, @Param("q") String query);
}
