package com.easyessay.domain.explore.repository;

import com.easyessay.domain.explore.entity.ExploreSaveEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExploreSaveRepository extends JpaRepository<ExploreSaveEntity, String> {
    boolean existsByExploreItemIdAndUserId(String exploreItemId, String userId);
    void deleteByExploreItemIdAndUserId(String exploreItemId, String userId);
    List<ExploreSaveEntity> findByUserId(String userId);
    List<ExploreSaveEntity> findByUserIdAndExploreItemIdIn(String userId, List<String> exploreItemIds);
}
