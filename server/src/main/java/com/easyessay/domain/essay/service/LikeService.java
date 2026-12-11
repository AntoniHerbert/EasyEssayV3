package com.easyessay.domain.essay.service;

import com.easyessay.domain.essay.entity.EssayEntity;
import com.easyessay.domain.essay.entity.EssayLikeEntity;
import com.easyessay.domain.essay.repository.EssayLikeRepository;
import com.easyessay.domain.essay.repository.EssayRepository;
import com.easyessay.exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class LikeService {

    private final EssayLikeRepository likeRepository;
    private final EssayRepository essayRepository;
    private final com.easyessay.domain.community.repository.TopicSubmissionRepository submissionRepository;
    private final com.easyessay.domain.community.repository.CommunityTopicRepository topicRepository;
    private final com.easyessay.domain.community.repository.CommunityMemberRepository memberRepository;
    private final com.easyessay.domain.community.repository.CommunityRepository communityRepository;

    public Map<String, Object> getLikesData(String essayId, String userId) {
        int count = likeRepository.countByEssayId(essayId);
        boolean isLiked = userId != null && !userId.isEmpty() && likeRepository.existsByEssayIdAndUserId(essayId, userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", count);
        result.put("isLiked", isLiked);
        return result;
    }

    @Transactional
    public Map<String, Object> toggleLike(String essayId, String userId) {
        EssayEntity essay = essayRepository.findById(essayId)
                .orElseThrow(() -> AppException.notFound("Essay not found"));

        if (essay.getAuthorId().equals(userId)) {
            throw AppException.badRequest("You cannot like your own essay");
        }
        if (!essay.isPublic() && !essay.getAuthorId().equals(userId)) {
            boolean linkedToCommunity = false;
            var sub = submissionRepository.findFirstByEssayId(essayId).orElse(null);
            if (sub != null && sub.getTopicId() != null) {
                var topic = topicRepository.findById(sub.getTopicId()).orElse(null);
                if (topic != null) {
                    linkedToCommunity = communityRepository.existsById(topic.getCommunityId());
                }
            }
            if (!linkedToCommunity) {
                throw AppException.forbidden("You cannot like a private essay");
            }
        }

        boolean isLiked = likeRepository.existsByEssayIdAndUserId(essayId, userId);
        if (isLiked) {
            likeRepository.deleteByEssayIdAndUserId(essayId, userId);
        } else {
            likeRepository.save(EssayLikeEntity.builder().essayId(essayId).userId(userId).build());
        }

        return getLikesData(essayId, userId);
    }
}
