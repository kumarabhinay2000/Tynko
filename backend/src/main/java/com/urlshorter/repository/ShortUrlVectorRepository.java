package com.urlshorter.repository;

import com.urlshorter.model.ShortUrlVectorEntry;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShortUrlVectorRepository extends JpaRepository<ShortUrlVectorEntry, Long> {

    List<ShortUrlVectorEntry> findByOwnerId(Long ownerId);

    void deleteByDocIdIn(Collection<String> docIds);

    void deleteByShortCode(String shortCode);

    void deleteByOwnerId(Long ownerId);
}
