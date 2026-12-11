package com.easyessay.domain.user.service;

import com.easyessay.domain.user.entity.FriendshipEntity;
import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.repository.FriendshipRepository;
import com.easyessay.domain.user.repository.UserProfileRepository;
import com.easyessay.exception.AppException;
import com.easyessay.notification.SocketService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FriendshipService {

    private final FriendshipRepository friendshipRepository;
    private final UserProfileRepository profileRepository;
    private final SocketService socketService;

    public List<FriendshipEntity> getFriendships(String targetUserId, String requestingUserId, String status) {
        if (!targetUserId.equals(requestingUserId)) {
            throw AppException.forbidden("You can only view your own friendships");
        }
        return friendshipRepository.findByUserIdAndOptionalStatus(targetUserId, status);
    }

    @Transactional
    public FriendshipEntity createFriendRequest(String requesterId, String addresseeId) {
        if (addresseeId.equals(requesterId)) {
            throw AppException.badRequest("You cannot send a friend request to yourself");
        }

        List<FriendshipEntity> existing = friendshipRepository.findAllByUserId(requesterId);
        for (FriendshipEntity f : existing) {
            if (f.getAddresseeId().equals(addresseeId) || f.getRequesterId().equals(addresseeId)) {
                throw AppException.conflict("Friendship or request already exists");
            }
        }

        FriendshipEntity friendship = FriendshipEntity.builder()
                .requesterId(requesterId)
                .addresseeId(addresseeId)
                .status("pending")
                .build();
        friendship = friendshipRepository.save(friendship);

        notifyFriendRequestAsync(requesterId, addresseeId);
        return friendship;
    }

    @Transactional
    public FriendshipEntity updateFriendshipStatus(String friendshipId, String userId, String status) {
        List<FriendshipEntity> userFriendships = friendshipRepository.findAllByUserId(userId);
        FriendshipEntity friendship = null;

        for (FriendshipEntity f : userFriendships) {
            if (f.getId().equals(friendshipId)) { friendship = f; break; }
        }
        if (friendship == null) {
            for (FriendshipEntity f : userFriendships) {
                if ((f.getRequesterId().equals(friendshipId) || f.getAddresseeId().equals(friendshipId)) && "pending".equals(f.getStatus())) {
                    friendship = f; break;
                }
            }
        }

        if (friendship == null) throw AppException.notFound("Friendship not found");
        if (!friendship.getAddresseeId().equals(userId) && !friendship.getRequesterId().equals(userId)) {
            throw AppException.forbidden("You are not authorized to update this request");
        }

        if ("rejected".equals(status)) {
            friendshipRepository.delete(friendship);
            friendship.setStatus("rejected");
            return friendship;
        }

        friendship.setStatus(status);
        friendship = friendshipRepository.save(friendship);

        if ("accepted".equals(status)) {
            notifyFriendAcceptedAsync(friendship.getRequesterId(), userId);
        }

        return friendship;
    }

    void notifyFriendRequestAsync(String requesterId, String addresseeId) {
        com.easyessay.notification.AfterCommit.runAsync(() -> {
            String name = profileRepository.findByUserId(requesterId)
                    .map(UserProfileEntity::getDisplayName).filter(n -> n != null && !n.isEmpty()).orElse("Someone");
            socketService.notifyFriendRequest(addresseeId, name);
        });
    }

    void notifyFriendAcceptedAsync(String requesterId, String accepterId) {
        com.easyessay.notification.AfterCommit.runAsync(() -> {
            String name = profileRepository.findByUserId(accepterId)
                    .map(UserProfileEntity::getDisplayName).filter(n -> n != null && !n.isEmpty()).orElse("Someone");
            socketService.notifyFriendRequestAccepted(requesterId, name);
        });
    }
}
