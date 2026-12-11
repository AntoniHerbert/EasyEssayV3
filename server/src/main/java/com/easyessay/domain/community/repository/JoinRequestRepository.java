package com.easyessay.domain.community.repository;

import com.easyessay.domain.community.entity.JoinRequestEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JoinRequestRepository extends JpaRepository<JoinRequestEntity, String> {
    List<JoinRequestEntity> findByCommunityIdOrderByCreatedAtDesc(String communityId);

    @Query(value = "SELECT * FROM join_requests WHERE community_id = :communityId AND user_id = :userId LIMIT 1", nativeQuery = true)
    Optional<JoinRequestEntity> findByCommunityIdAndUserId(@Param("communityId") String communityId, @Param("userId") String userId);

    List<JoinRequestEntity> findByUserIdAndStatusOrderByCreatedAtDesc(String userId, String status);
}
