package com.easyessay.domain.essay.repository;

import com.easyessay.domain.essay.entity.PeerReviewEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

public interface PeerReviewRepository extends JpaRepository<PeerReviewEntity, String> {

    Optional<PeerReviewEntity> findByEssayIdAndReviewerId(String essayId, String reviewerId);

    boolean existsByEssayIdAndReviewerId(String essayId, String reviewerId);

    @Query(value = "SELECT r.* FROM peer_reviews r WHERE r.essay_id = :essayId AND (CAST(:cursor AS timestamptz) IS NULL OR r.created_at < CAST(:cursor AS timestamptz)) ORDER BY r.created_at DESC LIMIT :#{#pageable.pageSize}", nativeQuery = true)
    List<PeerReviewEntity> findByEssayIdPaginated(@Param("essayId") String essayId, @Param("cursor") String cursor, Pageable pageable);

    @Query(value = "SELECT COUNT(*) FROM peer_reviews r WHERE r.essay_id = :essayId AND (r.is_submitted = true OR r.reviewer_id = 'AI')", nativeQuery = true)
    int countSubmittedByEssayId(@Param("essayId") String essayId);

    @Query(value = "SELECT CAST(COALESCE(AVG(r.overall_score), 0) AS double precision) FROM peer_reviews r WHERE r.essay_id = :essayId AND (r.is_submitted = true OR r.reviewer_id = 'AI')", nativeQuery = true)
    double avgScoreByEssayId(@Param("essayId") String essayId);

    void deleteAllByEssayId(String essayId);
}
