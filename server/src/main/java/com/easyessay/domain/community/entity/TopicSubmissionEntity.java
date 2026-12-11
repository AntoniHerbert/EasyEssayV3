package com.easyessay.domain.community.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "topic_submissions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class TopicSubmissionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "essay_id", nullable = false)
    private String essayId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(nullable = false)
    private String username;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String source = "community";

    @Column(name = "topic_id")
    private String topicId;

    @Column(name = "explore_content_id")
    private String exploreContentId;

    @Column(name = "is_reviewed", nullable = false)
    @Builder.Default
    @JsonProperty("isReviewed")
    private boolean isReviewed = false;

    @Column(name = "reviewed_by_id")
    private String reviewedById;

    @Column(name = "reviewed_at")
    private OffsetDateTime reviewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
