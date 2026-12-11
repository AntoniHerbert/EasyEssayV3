package com.easyessay.domain.community.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "community_topics")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CommunityTopicEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "community_id", nullable = false)
    private String communityId;

    @Column(nullable = false)
    private String title;

    private String description;

    @Column(name = "created_by_id", nullable = false)
    private String createdById;

    @Column(name = "created_by_name", nullable = false)
    private String createdByName;

    private OffsetDateTime deadline;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    @JsonProperty("isActive")
    private boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
