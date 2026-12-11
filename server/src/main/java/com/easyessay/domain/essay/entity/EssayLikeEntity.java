package com.easyessay.domain.essay.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "essay_likes",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "essay_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class EssayLikeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "essay_id", nullable = false)
    private String essayId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
