package com.easyessay.domain.essay.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "peer_reviews",
        uniqueConstraints = @UniqueConstraint(columnNames = {"essay_id", "reviewer_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PeerReviewEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "essay_id", nullable = false)
    private String essayId;

    @Column(name = "reviewer_id", nullable = false)
    private String reviewerId;

    @Column(name = "grammar_score", nullable = false) @Builder.Default private int grammarScore = 100;
    @Column(name = "style_score", nullable = false) @Builder.Default private int styleScore = 100;
    @Column(name = "clarity_score", nullable = false) @Builder.Default private int clarityScore = 100;
    @Column(name = "structure_score", nullable = false) @Builder.Default private int structureScore = 100;
    @Column(name = "content_score", nullable = false) @Builder.Default private int contentScore = 100;
    @Column(name = "research_score", nullable = false) @Builder.Default private int researchScore = 100;
    @Column(name = "overall_score", nullable = false) @Builder.Default private int overallScore = 600;

    @Type(JsonType.class)
    @Column(name = "rubric_scores", columnDefinition = "jsonb")
    private List<Map<String, Object>> rubricScores;

    @Type(JsonType.class)
    @Column(columnDefinition = "jsonb", nullable = false)
    @Builder.Default
    private List<Map<String, Object>> corrections = List.of();

    @Column(name = "review_comment")
    private String reviewComment;

    @Column(name = "is_submitted", nullable = false)
    @Builder.Default
    @JsonProperty("isSubmitted")
    private boolean isSubmitted = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
