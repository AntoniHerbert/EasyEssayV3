package com.easyessay.domain.community.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "communities")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CommunityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, unique = true, length = 8)
    private String code;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(name = "leader_id", nullable = false)
    private String leaderId;

    @Column(name = "leader_name", nullable = false)
    private String leaderName;

    @Column(name = "member_count", nullable = false)
    @Builder.Default
    private int memberCount = 1;

    @Column(name = "is_public", nullable = false)
    @Builder.Default
    @JsonProperty("isPublic")
    private boolean isPublic = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;
}
