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
@Table(name = "essays")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EssayEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", nullable = false)
    private String authorId;

    @Column(name = "author_name", nullable = false)
    private String authorName;

    @Column(name = "word_count", nullable = false)
    @Builder.Default
    private int wordCount = 0;

    @Column(name = "is_public", nullable = false)
    @Builder.Default
    @JsonProperty("isPublic")
    private boolean isPublic = false;

    @Column(name = "essay_type")
    private String essayType;

    @Column(name = "is_analyzed", nullable = false)
    @Builder.Default
    @JsonProperty("isAnalyzed")
    private boolean isAnalyzed = false;

    @Type(JsonType.class)
    @Column(columnDefinition = "jsonb")
    private List<Map<String, Object>> rubric;

    @Column(name = "rubric_name")
    private String rubricName;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "review_count", nullable = false)
    @Builder.Default
    private int reviewCount = 0;

    @Column(name = "average_score", nullable = false)
    @Builder.Default
    private int averageScore = 0;
}
