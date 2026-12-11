package com.easyessay.domain.explore.repository;

import com.easyessay.domain.explore.entity.ExploreItemEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.List;

public interface ExploreItemRepository extends JpaRepository<ExploreItemEntity, String> {

    @Query(value = """
        SELECT e.* FROM explore_items e
        WHERE (:type IS NULL OR e.type = CAST(:type AS explore_content_type))
        AND (:authorId IS NULL OR e.author_id = :authorId)
        AND (COALESCE(:search, '') = '' OR (LOWER(e.title) LIKE LOWER(CONCAT('%',:search,'%')) OR LOWER(e.subtitle) LIKE LOWER(CONCAT('%',:search,'%'))))
        AND (:cursor IS NULL OR e.created_at < CAST(:cursor AS timestamptz))
        ORDER BY e.created_at DESC
        LIMIT :#{#pageable.pageSize}
        """, nativeQuery = true)
    List<ExploreItemEntity> findFiltered(
            @Param("type") String type,
            @Param("authorId") String authorId,
            @Param("search") String search,
            @Param("cursor") String cursor,
            Pageable pageable);

    List<ExploreItemEntity> findByIdIn(List<String> ids);

    @Modifying
    @Query("UPDATE ExploreItemEntity e SET e.likesCount = e.likesCount + :likesDelta, e.savesCount = e.savesCount + :savesDelta WHERE e.id = :id")
    void updateCounts(@Param("id") String id, @Param("likesDelta") int likesDelta, @Param("savesDelta") int savesDelta);
}
