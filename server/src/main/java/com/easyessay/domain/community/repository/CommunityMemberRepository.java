package com.easyessay.domain.community.repository;

import com.easyessay.domain.community.entity.CommunityMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommunityMemberRepository extends JpaRepository<CommunityMemberEntity, String> {

    @Query(value = "SELECT * FROM community_members WHERE community_id = :communityId AND user_id = :userId LIMIT 1", nativeQuery = true)
    Optional<CommunityMemberEntity> findByCommunityIdAndUserId(@Param("communityId") String communityId, @Param("userId") String userId);

    @Query(value = "SELECT * FROM community_members WHERE community_id = :communityId ORDER BY joined_at DESC", nativeQuery = true)
    List<CommunityMemberEntity> findByCommunityId(@Param("communityId") String communityId);

    @Query(value = "SELECT cm.* FROM community_members cm INNER JOIN communities c ON cm.community_id = c.id WHERE cm.user_id = :userId ORDER BY cm.joined_at DESC", nativeQuery = true)
    List<CommunityMemberEntity> findByUserId(@Param("userId") String userId);

    void deleteByCommunityIdAndUserId(String communityId, String userId);

    @Modifying
    @Query("UPDATE CommunityMemberEntity m SET m.role = :role WHERE m.communityId = :communityId AND m.userId = :userId")
    int updateRole(@Param("communityId") String communityId, @Param("userId") String userId, @Param("role") String role);
}
