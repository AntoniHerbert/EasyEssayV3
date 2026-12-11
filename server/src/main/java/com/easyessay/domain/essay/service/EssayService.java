package com.easyessay.domain.essay.service;

import com.easyessay.domain.community.entity.CommunityMemberEntity;
import com.easyessay.domain.community.repository.CommunityMemberRepository;
import com.easyessay.domain.community.repository.CommunityTopicRepository;
import com.easyessay.domain.essay.entity.EssayEntity;
import com.easyessay.domain.essay.repository.EssayLikeRepository;
import com.easyessay.domain.essay.repository.EssayRepository;
import com.easyessay.domain.essay.repository.PeerReviewRepository;
import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.repository.UserProfileRepository;
import com.easyessay.exception.AppException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class EssayService {

    private final EssayRepository essayRepository;
    private final UserProfileRepository profileRepository;
    private final PeerReviewRepository reviewRepository;
    private final EssayLikeRepository likeRepository;
    private final CommunityMemberRepository memberRepository;
    private final CommunityTopicRepository topicRepository;
    private final com.easyessay.domain.community.repository.TopicSubmissionRepository submissionRepository;
    private final com.easyessay.domain.community.repository.CommunityRepository communityRepository;
    @Lazy
    private final AIService aiService;

    public Map<String, Object> getEssays(Boolean isPublic, String authorId, String excludeAuthorId,
                                          String search, String cursor, String statusFilter,
                                          String communityId, String topicId,
                                          String requestingUserId) {
        if (isPublic == null) isPublic = true;
        boolean isViewingOwnProfile = authorId != null && authorId.equals(requestingUserId);
        if (isViewingOwnProfile) isPublic = null;

        if (requestingUserId != null && (topicId != null || (communityId != null && !"all".equals(communityId)))) {
            boolean hasAccess = false;
            if (topicId != null) {
                var topic = topicRepository.findById(topicId).orElse(null);
                if (topic != null) {
                    hasAccess = memberRepository.findByCommunityIdAndUserId(topic.getCommunityId(), requestingUserId).isPresent();
                }
            } else {
                hasAccess = memberRepository.findByCommunityIdAndUserId(communityId, requestingUserId).isPresent();
            }
            if (hasAccess) isPublic = null;
        }

        String cursorStr = null;
        if (cursor != null && !cursor.isEmpty()) {
            try {
                OffsetDateTime.parse(cursor);
                cursorStr = cursor;
            } catch (Exception ignored) {
                cursorStr = null;
            }
        }

        if (search != null) {
            search = goTrimSpace(search);
            if (search.codePointCount(0, search.length()) > 100) search = search.substring(0, search.offsetByCodePoints(0, 100));
            if (search.isEmpty()) search = null;
        }

        int limit = 10;
        List<EssayEntity> essays = essayRepository.findFiltered(
                isPublic, authorId, excludeAuthorId, search, cursorStr, statusFilter,
                communityId,
                topicId,
                PageRequest.of(0, limit));

        String nextCursor = null;
        if (essays.size() == limit) {
            nextCursor = essays.get(essays.size() - 1).getCreatedAt()
                    .truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        }

        List<Map<String, Object>> enriched = essays.stream().map(this::enrichEssay).toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", enriched);
        result.put("nextCursor", nextCursor);
        return result;
    }

    public Map<String, Object> getEssay(String essayId, String requestingUserId) {
        EssayEntity essay = essayRepository.findById(essayId)
                .orElseThrow(() -> AppException.notFound("Essay not found"));

        boolean isAuthor = essay.getAuthorId().equals(requestingUserId);
        if (!essay.isPublic() && !isAuthor) {
            boolean isCommunityMember = false;
            var sub = submissionRepository.findFirstByEssayId(essayId).orElse(null);
            if (sub != null && sub.getTopicId() != null) {
                var topic = topicRepository.findById(sub.getTopicId()).orElse(null);
                if (topic != null) {
                    isCommunityMember = memberRepository.findByCommunityIdAndUserId(topic.getCommunityId(), requestingUserId).isPresent();
                }
            }
            if (!isCommunityMember) {
                throw AppException.forbidden("You do not have permission to view this private essay");
            }
        }

        Map<String, Object> result = enrichEssay(essay);
        int liveCount = reviewRepository.countSubmittedByEssayId(essayId);
        long liveAvg = Math.round(reviewRepository.avgScoreByEssayId(essayId));
        result.put("reviewCount", liveCount);
        result.put("averageScore", (double) liveAvg);
        return result;
    }

    @Transactional
    public EssayEntity createEssay(String userId, String title, String content, boolean isPublicFlag,
                                    String essayType, String rubricName, List<Map<String, Object>> rubric) {
        UserProfileEntity profile = profileRepository.findByUserId(userId).orElse(null);
        String authorName = profile != null ? profile.getDisplayName() : "Anonymous";

        int wordCount = goFieldsCount(content);
        List<Map<String, Object>> normalizedRubric = normalizeRubric(rubric);
        if (normalizedRubric != null && normalizedRubric.isEmpty()) normalizedRubric = null;

        EssayEntity essay = EssayEntity.builder()
                .title(title).content(content).authorId(userId).authorName(authorName)
                .wordCount(wordCount).isPublic(isPublicFlag).essayType(essayType)
                .rubricName(rubricName).rubric(normalizedRubric)
                .build();
        essay = essayRepository.save(essay);

        if (isPublicFlag) {
            log.info("[EssayService] Triggering auto-analysis for essay: {}", essay.getId());
            String essayIdCopy = essay.getId();
            com.easyessay.notification.AfterCommit.runAsync(() -> aiService.analyzeEssayAsync(essayIdCopy, "pt-BR"));
        }

        return essay;
    }

    @Transactional
    public EssayEntity updateEssay(String essayId, String requestingUserId, String title, String content,
                                    Boolean isPublicFlag, String essayType, String rubricName,
                                    List<Map<String, Object>> rubric) {
        EssayEntity essay = essayRepository.findById(essayId)
                .orElseThrow(() -> new AppException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Falha ao atualizar redação"));

        if (!essay.getAuthorId().equals(requestingUserId)) {
            throw AppException.forbidden("You are not allowed to edit this essay");
        }

        if (title != null) essay.setTitle(title);
        if (content != null) {
            essay.setContent(content);
            essay.setWordCount(goFieldsCount(content));
        }
        if (isPublicFlag != null) essay.setPublic(isPublicFlag);
        if (essayType != null) essay.setEssayType(essayType);
        if (rubricName != null) essay.setRubricName(rubricName);
        if (rubric != null) essay.setRubric(normalizeRubric(rubric));

        return essayRepository.save(essay);
    }

    public static String goTrimSpace(String s) {
        int start = 0, end = s.length();
        while (start < end) {
            int cp = s.codePointAt(start);
            if (!isGoSpace(cp)) break;
            start += Character.charCount(cp);
        }
        while (end > start) {
            int cp = s.codePointBefore(end);
            if (!isGoSpace(cp)) break;
            end -= Character.charCount(cp);
        }
        return s.substring(start, end);
    }

    static int goFieldsCount(String s) {
        int count = 0;
        boolean inField = false;
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (isGoSpace(cp)) {
                inField = false;
            } else if (!inField) {
                inField = true;
                count++;
            }
        }
        return count;
    }

    private static boolean isGoSpace(int cp) {
        if (cp <= 0xFF) {
            return cp == '\t' || cp == '\n' || cp == 0x0B || cp == '\f' || cp == '\r' || cp == ' ' || cp == 0x85 || cp == 0xA0;
        }
        if (cp == 0x1680 || (cp >= 0x2000 && cp <= 0x200A) || cp == 0x2028 || cp == 0x2029 || cp == 0x202F || cp == 0x205F || cp == 0x3000) {
            return true;
        }
        return false;
    }

    private static List<Map<String, Object>> normalizeRubric(List<Map<String, Object>> in) {
        if (in == null) return null;
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> m : in) {
            Map<String, Object> src = m != null ? m : Map.of();
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("name", src.get("name") instanceof String s ? s : "");
            r.put("maxScore", src.get("maxScore") instanceof Number n ? n.intValue() : 0);
            String description = src.get("description") instanceof String s ? s : "";
            if (!description.isEmpty()) r.put("description", description);
            out.add(r);
        }
        return out;
    }

    @Transactional
    public void deleteEssay(String essayId, String requestingUserId) {
        EssayEntity essay = essayRepository.findById(essayId)
                .orElseThrow(() -> AppException.notFound("Essay not found"));

        if (!essay.getAuthorId().equals(requestingUserId)) {
            throw AppException.forbidden("You are not allowed to delete this essay");
        }

        reviewRepository.deleteAllByEssayId(essayId);
        likeRepository.deleteAllByEssayId(essayId);
        essayRepository.delete(essay);
    }

    private Map<String, Object> enrichEssay(EssayEntity e) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", e.getId()); map.put("title", e.getTitle()); map.put("content", e.getContent());
        map.put("authorId", e.getAuthorId());

        String authorName = e.getAuthorName();
        profileRepository.findByUserId(e.getAuthorId()).ifPresent(profile -> {
            if (profile.getDisplayName() != null && !profile.getDisplayName().isEmpty()) {
                map.put("authorName", profile.getDisplayName());
            }
        });
        if (!map.containsKey("authorName")) map.put("authorName", authorName);

        map.put("wordCount", e.getWordCount()); map.put("isPublic", e.isPublic());
        map.put("essayType", e.getEssayType()); map.put("isAnalyzed", e.isAnalyzed());
        map.put("rubric", e.getRubric()); map.put("rubricName", e.getRubricName());
        map.put("createdAt", e.getCreatedAt()); map.put("updatedAt", e.getUpdatedAt());
        map.put("reviewCount", e.getReviewCount()); map.put("averageScore", e.getAverageScore());

        String source = null;
        String topicTitle = null;
        String communityId = null;
        String communityName = null;

        var sub = submissionRepository.findFirstByEssayId(e.getId()).orElse(null);
        if (sub != null) {
            source = sub.getSource();
            if (sub.getTopicId() != null) {
                var topic = topicRepository.findById(sub.getTopicId()).orElse(null);
                if (topic != null) {
                    topicTitle = topic.getTitle();
                    var community = communityRepository.findById(topic.getCommunityId()).orElse(null);
                    if (community != null) {
                        communityId = community.getId();
                        communityName = community.getName();
                    }
                }
            }
        }
        map.put("source", source);
        map.put("topicTitle", topicTitle);
        map.put("communityId", communityId);
        map.put("communityName", communityName);

        return map;
    }
}
