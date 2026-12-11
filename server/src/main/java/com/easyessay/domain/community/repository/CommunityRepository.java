package com.easyessay.domain.community.repository;

import com.easyessay.domain.community.entity.CommunityEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;

public interface CommunityRepository extends JpaRepository<CommunityEntity, String> {

    @Query(value = """
        SELECT c.* FROM communities c
        WHERE (COALESCE(:search, '') = '' OR (LOWER(c.name) LIKE LOWER(CONCAT('%',:search,'%')) OR LOWER(c.description) LIKE LOWER(CONCAT('%',:search,'%'))))
        AND (CAST(:cursor AS timestamptz) IS NULL OR c.created_at < CAST(:cursor AS timestamptz))
        ORDER BY c.created_at DESC
        LIMIT :#{#pageable.pageSize}
        """, nativeQuery = true)
    List<CommunityEntity> findFiltered(@Param("search") String search, @Param("cursor") String cursor, Pageable pageable);

    @Query(value = """
        SELECT c.* FROM communities c
        INNER JOIN community_members cm ON cm.community_id = c.id AND cm.user_id = :userId
        WHERE (COALESCE(:search, '') = '' OR (LOWER(c.name) LIKE LOWER(CONCAT('%',:search,'%')) OR LOWER(c.description) LIKE LOWER(CONCAT('%',:search,'%'))))
        AND (CAST(:cursor AS timestamptz) IS NULL OR c.created_at < CAST(:cursor AS timestamptz))
        ORDER BY c.created_at DESC
        LIMIT :#{#pageable.pageSize}
        """, nativeQuery = true)
    List<CommunityEntity> findFilteredByMember(@Param("search") String search, @Param("userId") String userId,
                                                @Param("cursor") String cursor, Pageable pageable);

    @Modifying
    @Query("UPDATE CommunityEntity c SET c.memberCount = c.memberCount + :delta WHERE c.id = :id")
    void updateMemberCount(@Param("id") String id, @Param("delta") int delta);

    @Modifying
    @Query("UPDATE CommunityEntity c SET c.leaderId = :leaderId, c.leaderName = :leaderName, c.updatedAt = :now WHERE c.id = :id")
    void updateLeader(@Param("id") String id, @Param("leaderId") String leaderId, @Param("leaderName") String leaderName, @Param("now") OffsetDateTime now);
}
