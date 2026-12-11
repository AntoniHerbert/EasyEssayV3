package com.easyessay.domain.explore.repository;

import com.easyessay.domain.explore.entity.ExploreLikeEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExploreLikeRepository extends JpaRepository<ExploreLikeEntity, String> {
    boolean existsByExploreItemIdAndUserId(String exploreItemId, String userId);
    void deleteByExploreItemIdAndUserId(String exploreItemId, String userId);
    List<ExploreLikeEntity> findByUserIdAndExploreItemIdIn(String userId, List<String> exploreItemIds);
}
