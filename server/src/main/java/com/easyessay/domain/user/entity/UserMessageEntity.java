package com.easyessay.domain.user.entity;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;

@Entity
@Table(name = "user_messages")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class UserMessageEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "from_user_id", nullable = false)
    private String fromUserId;

    @Column(name = "to_user_id", nullable = false)
    private String toUserId;

    @Column(nullable = false)
    private String message;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String type = "text";

    @Column(name = "related_essay_id")
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String relatedEssayId;

    @Column(name = "is_read", nullable = false)
    @Builder.Default
    @JsonProperty("isRead")
    private boolean isRead = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
