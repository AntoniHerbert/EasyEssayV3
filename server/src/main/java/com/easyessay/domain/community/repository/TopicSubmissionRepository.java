package com.easyessay.domain.community.repository;

import com.easyessay.domain.community.entity.TopicSubmissionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TopicSubmissionRepository extends JpaRepository<TopicSubmissionEntity, String> {

    @Query(value = "SELECT * FROM topic_submissions WHERE source = :source AND (topic_id = :contextId OR explore_content_id = :contextId) ORDER BY created_at DESC", nativeQuery = true)
    List<TopicSubmissionEntity> findByContextAndSource(@Param("contextId") String contextId, @Param("source") String source);

    @Query(value = "SELECT * FROM topic_submissions WHERE source = :source AND (topic_id = :contextId OR explore_content_id = :contextId) AND user_id = :userId LIMIT 1", nativeQuery = true)
    Optional<TopicSubmissionEntity> findByContextUserAndSource(@Param("contextId") String contextId, @Param("userId") String userId, @Param("source") String source);

    Optional<TopicSubmissionEntity> findFirstByEssayId(String essayId);
}
