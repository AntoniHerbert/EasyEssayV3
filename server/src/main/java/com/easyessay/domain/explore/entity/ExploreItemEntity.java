package com.easyessay.domain.explore.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.hypersistence.utils.hibernate.type.json.JsonType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Type;

import java.time.OffsetDateTime;
import java.util.Map;

@Entity
@Table(name = "explore_items")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ExploreItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false)
    @org.hibernate.annotations.ColumnTransformer(write = "CAST(? AS explore_content_type)")
    private String type;

    @Column(nullable = false)
    private String title;

    private String subtitle;

    @Column(name = "author_id", nullable = false)
    private String authorId;

    @Column(name = "author_name", nullable = false)
    private String authorName;

    @Type(JsonType.class)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> payload;

    @Column(name = "likes_count", nullable = false)
    @Builder.Default
    private int likesCount = 0;

    @Column(name = "saves_count", nullable = false)
    @Builder.Default
    private int savesCount = 0;

    @Column(name = "is_featured", nullable = false)
    @Builder.Default
    @JsonProperty("isFeatured")
    private boolean isFeatured = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(length = 10)
    @Builder.Default
    private String language = "pt";
}
