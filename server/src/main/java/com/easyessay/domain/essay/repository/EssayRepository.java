package com.easyessay.domain.essay.repository;

import com.easyessay.domain.essay.entity.EssayEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EssayRepository extends JpaRepository<EssayEntity, String> {

    @Query(value = """
        SELECT e.* FROM essays e
        LEFT JOIN topic_submissions ts ON e.id = ts.essay_id
        LEFT JOIN community_topics ct ON ts.topic_id = ct.id
        LEFT JOIN communities c ON ct.community_id = c.id
        WHERE (CAST(:topicId AS text) IS NULL OR ts.topic_id = :topicId OR ts.explore_content_id = :topicId)
        AND (CAST(:communityId AS text) IS NULL
             OR (:communityId = 'all' AND c.id IS NOT NULL)
             OR c.id = :communityId)
        AND (CAST(:authorId AS text) IS NULL OR e.author_id = :authorId)
        AND (CAST(:authorId AS text) IS NOT NULL OR CAST(:isPublic AS boolean) IS NULL OR e.is_public = :isPublic)
        AND (CAST(:status AS text) IS NULL
             OR (:status = 'drafts' AND e.is_public = false AND e.is_analyzed = false AND ts.id IS NULL)
             OR (:status = 'analyzed' AND e.is_analyzed = true)
             OR (:status = 'submitted' AND ts.id IS NOT NULL)
             OR :status = 'all')
        AND (CAST(:cursor AS timestamptz) IS NULL OR e.created_at < CAST(:cursor AS timestamptz))
        AND (CAST(:excludeAuthorId AS text) IS NULL OR e.author_id <> :excludeAuthorId)
        AND (CAST(:search AS text) IS NULL OR e.title ILIKE CONCAT('%', :search, '%') OR e.content ILIKE CONCAT('%', :search, '%'))
        ORDER BY e.created_at DESC
        LIMIT :#{#pageable.pageSize}
        """, nativeQuery = true)
    List<EssayEntity> findFiltered(
            @Param("isPublic") Boolean isPublic,
            @Param("authorId") String authorId,
            @Param("excludeAuthorId") String excludeAuthorId,
            @Param("search") String search,
            @Param("cursor") String cursor,
            @Param("status") String status,
            @Param("communityId") String communityId,
            @Param("topicId") String topicId,
            Pageable pageable);

    @Modifying
    @Query("UPDATE EssayEntity e SET e.reviewCount = :count, e.averageScore = :avg WHERE e.id = :id")
    void updateStats(@Param("id") String id, @Param("count") int count, @Param("avg") int avg);
}
