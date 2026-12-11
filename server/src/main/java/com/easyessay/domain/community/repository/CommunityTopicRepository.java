package com.easyessay.domain.community.repository;

import com.easyessay.domain.community.entity.CommunityTopicEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CommunityTopicRepository extends JpaRepository<CommunityTopicEntity, String> {
    List<CommunityTopicEntity> findByCommunityIdOrderByCreatedAtDesc(String communityId);
}
