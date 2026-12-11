package com.easyessay.domain.user.service;

import com.easyessay.domain.user.entity.UserMessageEntity;
import com.easyessay.domain.user.repository.UserMessageRepository;
import com.easyessay.exception.AppException;
import com.easyessay.notification.SocketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class MessageService {

    private final UserMessageRepository messageRepository;
    private final SocketService socketService;

    @Value("${app.encryption-key}")
    private String encryptionKey;

    public List<UserMessageEntity> getUserMessages(String targetUserId, String requestingUserId, boolean unreadOnly) {
        if (!targetUserId.equals(requestingUserId)) {
            throw AppException.forbidden("Forbidden: You can only fetch your own messages");
        }
        List<UserMessageEntity> messages = messageRepository.findUserMessages(targetUserId, unreadOnly);
        return messages.stream().map(m -> withMessage(m, decryptMsg(m.getMessage()))).toList();
    }

    @Transactional
    public UserMessageEntity sendMessage(String fromUserId, String toUserId, String message, String type, String relatedEssayId) {
        if (toUserId.equals(fromUserId)) {
            throw AppException.badRequest("You cannot send a message to yourself");
        }

        String originalContent = message;
        String encrypted = encryptMsg(message);

        UserMessageEntity msg = UserMessageEntity.builder()
                .fromUserId(fromUserId)
                .toUserId(toUserId)
                .message(encrypted)
                .type(type != null && !type.isEmpty() ? type : "text")
                .relatedEssayId(relatedEssayId)
                .build();
        msg = messageRepository.saveAndFlush(msg);
        UserMessageEntity response = withMessage(msg, originalContent);

        notifyAsync(toUserId, response);
        return response;
    }

    @Transactional
    public UserMessageEntity markAsRead(String messageId, String requestingUserId) {
        UserMessageEntity msg = messageRepository.findById(messageId)
                .orElseThrow(() -> AppException.notFound("Message not found"));

        if (!msg.getToUserId().equals(requestingUserId)) {
            throw AppException.forbidden("Forbidden");
        }

        if (!msg.isRead()) {
            msg.setRead(true);
            msg = messageRepository.saveAndFlush(msg);
        }

        return withMessage(msg, decryptMsg(msg.getMessage()));
    }

    private static UserMessageEntity withMessage(UserMessageEntity m, String text) {
        UserMessageEntity copy = UserMessageEntity.builder()
                .fromUserId(m.getFromUserId())
                .toUserId(m.getToUserId())
                .message(text)
                .type(m.getType())
                .relatedEssayId(m.getRelatedEssayId())
                .build();
        copy.setId(m.getId());
        copy.setRead(m.isRead());
        copy.setCreatedAt(m.getCreatedAt());
        return copy;
    }

    void notifyAsync(String toUserId, UserMessageEntity msg) {
        com.easyessay.notification.AfterCommit.runAsync(() -> socketService.notifyNewMessage(toUserId, msg));
    }

    private byte[] getKey() {
        byte[] key = encryptionKey.getBytes(StandardCharsets.UTF_8);
        if (key.length != 32) return "0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8);
        return key;
    }

    private String encryptMsg(String plainText) {
        try {
            byte[] key = getKey();
            SecretKeySpec keySpec = new SecretKeySpec(key, "AES");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            byte[] nonce = new byte[12];
            new SecureRandom().nextBytes(nonce);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(128, nonce);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec);
            byte[] cipherText = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            byte[] result = new byte[nonce.length + cipherText.length];
            System.arraycopy(nonce, 0, result, 0, nonce.length);
            System.arraycopy(cipherText, 0, result, nonce.length, cipherText.length);
            return HexFormat.of().formatHex(result);
        } catch (Exception e) {
            log.warn("Encryption failed, storing plaintext: {}", e.getMessage());
            return plainText;
        }
    }

    private String decryptMsg(String encryptedHex) {
        try {
            byte[] data = HexFormat.of().parseHex(encryptedHex);
            byte[] key = getKey();
            SecretKeySpec keySpec = new SecretKeySpec(key, "AES");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            int nonceSize = 12;
            if (data.length < nonceSize) return encryptedHex;
            byte[] nonce = new byte[nonceSize];
            System.arraycopy(data, 0, nonce, 0, nonceSize);
            byte[] cipherText = new byte[data.length - nonceSize];
            System.arraycopy(data, nonceSize, cipherText, 0, cipherText.length);
            GCMParameterSpec gcmSpec = new GCMParameterSpec(128, nonce);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec);
            return new String(cipher.doFinal(cipherText), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return encryptedHex;
        }
    }
}
