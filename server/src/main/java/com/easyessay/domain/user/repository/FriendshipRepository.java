package com.easyessay.domain.user.repository;

import com.easyessay.domain.user.entity.FriendshipEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface FriendshipRepository extends JpaRepository<FriendshipEntity, String> {

    @Query(value = "SELECT f.* FROM friendships f WHERE (f.requester_id = :userId OR f.addressee_id = :userId) AND (COALESCE(:status, '') = '' OR f.status = :status) ORDER BY f.created_at DESC", nativeQuery = true)
    List<FriendshipEntity> findByUserIdAndOptionalStatus(@Param("userId") String userId, @Param("status") String status);

    @Query("SELECT f FROM FriendshipEntity f WHERE f.requesterId = :userId OR f.addresseeId = :userId ORDER BY f.createdAt DESC")
    List<FriendshipEntity> findAllByUserId(@Param("userId") String userId);
}
