package com.easyessay.domain.user.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "user_profiles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UserProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "user_id", nullable = false, unique = true)
    private String userId;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String bio;

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String avatar;

    @Column(name = "total_essays", nullable = false)
    @Builder.Default
    private int totalEssays = 0;

    @Column(name = "total_words", nullable = false)
    @Builder.Default
    private int totalWords = 0;

    @Column(name = "average_score", nullable = false)
    @Builder.Default
    private int averageScore = 0;

    @Column(nullable = false)
    @Builder.Default
    private int streak = 0;

    @Column(nullable = false)
    @Builder.Default
    private int level = 1;

    @Column(nullable = false)
    @Builder.Default
    private int experience = 0;

    @CreationTimestamp
    @Column(name = "joined_at", nullable = false, updatable = false)
    private OffsetDateTime joinedAt;

    @Column(name = "last_active_at", nullable = false)
    private OffsetDateTime lastActiveAt;

    @PrePersist
    protected void onPersist() {
        if (lastActiveAt == null) {
            lastActiveAt = OffsetDateTime.now();
        }
    }
}
