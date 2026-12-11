package com.easyessay.domain.user.repository;

import com.easyessay.domain.user.entity.UserProfileEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserProfileRepository extends JpaRepository<UserProfileEntity, String> {

    Optional<UserProfileEntity> findByUserId(String userId);

    boolean existsByUserId(String userId);

    void deleteByUserId(String userId);

    @Query("""
        SELECT p FROM UserProfileEntity p
        JOIN UserEntity u ON p.userId = u.id
        WHERE (COALESCE(:search, '') = '' 
               OR LOWER(CAST(p.displayName AS String)) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(CAST(u.username AS String)) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
        ORDER BY p.totalEssays DESC, p.id DESC
        """)
    List<UserProfileEntity> findAllProfiles(@Param("search") String search, Pageable pageable);

    @Query("""
        SELECT p FROM UserProfileEntity p
        JOIN UserEntity u ON p.userId = u.id
        WHERE (COALESCE(:search, '') = '' 
               OR LOWER(CAST(p.displayName AS String)) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%'))
               OR LOWER(CAST(u.username AS String)) LIKE LOWER(CONCAT('%', CAST(:search AS String), '%')))
        AND (p.totalEssays < :cursorEssays OR (p.totalEssays = :cursorEssays AND p.id < :cursorId))
        ORDER BY p.totalEssays DESC, p.id DESC
        """)
    List<UserProfileEntity> findAllProfilesAfterCursor(
            @Param("search") String search,
            @Param("cursorEssays") int cursorEssays,
            @Param("cursorId") String cursorId,
            Pageable pageable);

    @Query("SELECT COUNT(p) + 1 FROM UserProfileEntity p WHERE p.totalEssays > (SELECT p2.totalEssays FROM UserProfileEntity p2 WHERE p2.userId = :userId)")
    int getRank(@Param("userId") String userId);

    @Modifying
    @Query("UPDATE UserProfileEntity p SET p.totalEssays = p.totalEssays + 1, p.totalWords = p.totalWords + :wordCount WHERE p.userId = :userId")
    void updateStats(@Param("userId") String userId, @Param("wordCount") int wordCount);
}
