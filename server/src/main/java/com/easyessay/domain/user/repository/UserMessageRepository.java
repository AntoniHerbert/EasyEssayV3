package com.easyessay.domain.user.repository;

import com.easyessay.domain.user.entity.UserMessageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface UserMessageRepository extends JpaRepository<UserMessageEntity, String> {

    @Query("SELECT m FROM UserMessageEntity m WHERE (:unreadOnly = true AND m.toUserId = :userId AND m.isRead = false) OR (:unreadOnly = false AND (m.fromUserId = :userId OR m.toUserId = :userId)) ORDER BY m.createdAt DESC")
    List<UserMessageEntity> findUserMessages(@Param("userId") String userId, @Param("unreadOnly") boolean unreadOnly);
}
