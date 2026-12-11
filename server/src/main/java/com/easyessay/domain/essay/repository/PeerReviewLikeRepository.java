package com.easyessay.domain.essay.repository;

import com.easyessay.domain.essay.entity.PeerReviewLikeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PeerReviewLikeRepository extends JpaRepository<PeerReviewLikeEntity, String> {
    int countByReviewId(String reviewId);
    boolean existsByReviewIdAndUserId(String reviewId, String userId);
    void deleteByReviewIdAndUserId(String reviewId, String userId);
}
