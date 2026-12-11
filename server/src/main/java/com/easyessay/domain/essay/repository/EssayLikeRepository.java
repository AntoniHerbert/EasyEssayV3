package com.easyessay.domain.essay.repository;

import com.easyessay.domain.essay.entity.EssayLikeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EssayLikeRepository extends JpaRepository<EssayLikeEntity, String> {
    int countByEssayId(String essayId);
    boolean existsByEssayIdAndUserId(String essayId, String userId);
    Optional<EssayLikeEntity> findByEssayIdAndUserId(String essayId, String userId);
    void deleteByEssayIdAndUserId(String essayId, String userId);
    void deleteAllByEssayId(String essayId);
}
