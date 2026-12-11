package com.easyessay.domain.essay.service;

import com.easyessay.domain.essay.entity.EssayEntity;
import com.easyessay.domain.essay.entity.PeerReviewEntity;
import com.easyessay.domain.essay.entity.PeerReviewLikeEntity;
import com.easyessay.domain.essay.repository.EssayRepository;
import com.easyessay.domain.essay.repository.PeerReviewLikeRepository;
import com.easyessay.domain.essay.repository.PeerReviewRepository;
import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.repository.UserProfileRepository;
import com.easyessay.exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final PeerReviewRepository reviewRepository;
    private final EssayRepository essayRepository;
    private final PeerReviewLikeRepository reviewLikeRepository;
    private final UserProfileRepository profileRepository;

    public Map<String, Object> getReviewsByEssayId(String essayId, String cursorStr) {
        int limit = 10;
        String cursor = null;
        if (cursorStr != null && !cursorStr.isEmpty()) {
            try {
                OffsetDateTime.parse(cursorStr);
                cursor = cursorStr;
            } catch (Exception ignored) {
                cursor = null;
            }
        }

        List<PeerReviewEntity> reviews = reviewRepository.findByEssayIdPaginated(essayId, cursor, PageRequest.of(0, limit));

        List<Map<String, Object>> enriched = reviews.stream().map(r -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", r.getId()); map.put("essayId", r.getEssayId()); map.put("reviewerId", r.getReviewerId());
            map.put("grammarScore", r.getGrammarScore()); map.put("styleScore", r.getStyleScore());
            map.put("clarityScore", r.getClarityScore()); map.put("structureScore", r.getStructureScore());
            map.put("contentScore", r.getContentScore()); map.put("researchScore", r.getResearchScore());
            map.put("overallScore", r.getOverallScore()); map.put("rubricScores", r.getRubricScores());
            map.put("corrections", r.getCorrections()); map.put("reviewComment", r.getReviewComment());
            map.put("isSubmitted", r.isSubmitted()); map.put("createdAt", r.getCreatedAt()); map.put("updatedAt", r.getUpdatedAt());
            String displayName = profileRepository.findByUserId(r.getReviewerId()).map(UserProfileEntity::getDisplayName).orElse(null);
            String reviewerName;
            if (displayName != null && !displayName.isEmpty()) reviewerName = displayName;
            else if ("AI".equals(r.getReviewerId())) reviewerName = "AI Assistant";
            else reviewerName = "Anonymous";
            map.put("reviewerName", reviewerName);
            return map;
        }).toList();

        String nextCursor = null;
        if (reviews.size() == limit) {
            nextCursor = reviews.get(reviews.size() - 1).getCreatedAt()
                    .truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", enriched);
        result.put("nextCursor", nextCursor);
        return result;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public Map<String, Object> createReview(String essayId, String reviewerId, Map<String, Object> data) {
        EssayEntity essay = essayRepository.findById(essayId).orElseThrow(() -> AppException.notFound("Essay not found"));
        if (essay.getAuthorId().equals(reviewerId)) throw AppException.forbidden("You cannot review your own essay");

        var existing = reviewRepository.findByEssayIdAndReviewerId(essayId, reviewerId);
        if (existing.isPresent()) {
            return Map.of("review", existing.get(), "isNew", false);
        }

        List<Map<String, Object>> rubricScores = normalizeRubricScores((List<Object>) data.get("rubricScores"));
        List<Map<String, Object>> corrections = normalizeCorrections((List<Object>) data.get("corrections"));

        if (essay.getRubric() != null && !essay.getRubric().isEmpty() && rubricScores != null && !rubricScores.isEmpty()) {
            Set<Object> names = new HashSet<>();
            for (Map<String, Object> rc : essay.getRubric()) names.add(rc.get("name"));
            for (Map<String, Object> score : rubricScores) {
                String categoryName = (String) score.get("categoryName");
                if (!names.contains(categoryName)) {
                    throw AppException.badRequest("INVALID_RUBRIC_CATEGORY: " + categoryName);
                }
            }
        }

        PeerReviewEntity review = PeerReviewEntity.builder()
                .essayId(essayId).reviewerId(reviewerId)
                .grammarScore(getInt(data, "grammarScore", 0)).styleScore(getInt(data, "styleScore", 0))
                .clarityScore(getInt(data, "clarityScore", 0)).structureScore(getInt(data, "structureScore", 0))
                .contentScore(getInt(data, "contentScore", 0)).researchScore(getInt(data, "researchScore", 0))
                .overallScore(getInt(data, "overallScore", 0))
                .rubricScores(rubricScores != null && !rubricScores.isEmpty() ? rubricScores : null)
                .corrections(corrections != null && !corrections.isEmpty() ? corrections : new ArrayList<>())
                .reviewComment(data.get("reviewComment") instanceof String s ? s : null)
                .isSubmitted(Boolean.TRUE.equals(data.get("isSubmitted")))
                .build();
        review = reviewRepository.save(review);
        updateEssayStats(essayId);

        return Map.of("review", review, "isNew", true);
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public PeerReviewEntity updateReview(String reviewId, String userId, Map<String, Object> data) {
        PeerReviewEntity review = reviewRepository.findById(reviewId).orElseThrow(() -> AppException.notFound("Review not found"));
        if (!review.getReviewerId().equals(userId)) throw AppException.forbidden("Forbidden: You cannot edit this review");

        applyScores(review, data);
        if (data.get("corrections") != null) review.setCorrections(normalizeCorrections((List<Object>) data.get("corrections")));
        if (data.get("rubricScores") != null) review.setRubricScores(normalizeRubricScores((List<Object>) data.get("rubricScores")));
        if (data.get("reviewComment") instanceof String s) review.setReviewComment(s);
        if (data.get("isSubmitted") instanceof Boolean b) review.setSubmitted(b);
        review.setUpdatedAt(OffsetDateTime.now());

        review = reviewRepository.save(review);
        updateEssayStats(review.getEssayId());
        return review;
    }

    @Transactional
    @SuppressWarnings("unchecked")
    public PeerReviewEntity addCorrection(String reviewId, String userId, Map<String, Object> data) {
        PeerReviewEntity review = reviewRepository.findById(reviewId).orElseThrow(() -> AppException.notFound("Review not found"));
        if (!review.getReviewerId().equals(userId)) throw AppException.forbidden("Forbidden: You cannot add corrections to this review");
        if (review.isSubmitted()) throw AppException.badRequest("Cannot add corrections to a submitted review");

        String category = data.get("category") instanceof String s ? s : "";
        if (!category.isEmpty()) {
            EssayEntity essay = essayRepository.findById(review.getEssayId()).orElse(null);
            if (essay != null && essay.getRubric() != null && !essay.getRubric().isEmpty()) {
                boolean found = false;
                for (Map<String, Object> rc : essay.getRubric()) {
                    if (category.equals(rc.get("name"))) { found = true; break; }
                }
                if (!found) throw AppException.badRequest("INVALID_RUBRIC_CATEGORY: " + category);
            }
        }

        List<Map<String, Object>> existingCorrections = normalizeCorrections(
                review.getCorrections() != null ? new ArrayList<Object>(review.getCorrections()) : null);
        List<Map<String, Object>> corrections = new ArrayList<>(existingCorrections != null ? existingCorrections : List.of());
        Map<String, Object> correction = new LinkedHashMap<>();
        correction.put("category", category);
        correction.put("selectedText", data.get("selectedText") instanceof String s ? s : "");
        correction.put("textStartIndex", getInt(data, "textStartIndex", 0));
        correction.put("textEndIndex", getInt(data, "textEndIndex", 0));
        correction.put("comment", data.get("comment") instanceof String s ? s : "");
        corrections.add(correction);
        review.setCorrections(corrections);

        applyScores(review, data);
        review.setUpdatedAt(OffsetDateTime.now());

        review = reviewRepository.save(review);
        updateEssayStats(review.getEssayId());
        return review;
    }

    private void applyScores(PeerReviewEntity review, Map<String, Object> data) {
        if (data.get("grammarScore") instanceof Number n) review.setGrammarScore(n.intValue());
        if (data.get("styleScore") instanceof Number n) review.setStyleScore(n.intValue());
        if (data.get("clarityScore") instanceof Number n) review.setClarityScore(n.intValue());
        if (data.get("structureScore") instanceof Number n) review.setStructureScore(n.intValue());
        if (data.get("contentScore") instanceof Number n) review.setContentScore(n.intValue());
        if (data.get("researchScore") instanceof Number n) review.setResearchScore(n.intValue());
        if (data.get("overallScore") instanceof Number n) review.setOverallScore(n.intValue());
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> normalizeRubricScores(List<Object> in) {
        if (in == null) return null;
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : in) {
            Map<String, Object> m = o instanceof Map<?, ?> mm ? (Map<String, Object>) mm : Map.of();
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("categoryName", m.get("categoryName") instanceof String s ? s : "");
            r.put("score", m.get("score") instanceof Number n ? n.intValue() : 0);
            r.put("maxScore", m.get("maxScore") instanceof Number n ? n.intValue() : 0);
            String feedback = m.get("feedback") instanceof String s ? s : "";
            if (!feedback.isEmpty()) r.put("feedback", feedback);
            out.add(r);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> normalizeCorrections(List<Object> in) {
        if (in == null) return null;
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object o : in) {
            Map<String, Object> m = o instanceof Map<?, ?> mm ? (Map<String, Object>) mm : Map.of();
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("category", m.get("category") instanceof String s ? s : "");
            c.put("selectedText", m.get("selectedText") instanceof String s ? s : "");
            c.put("textStartIndex", m.get("textStartIndex") instanceof Number n ? n.intValue() : 0);
            c.put("textEndIndex", m.get("textEndIndex") instanceof Number n ? n.intValue() : 0);
            c.put("comment", m.get("comment") instanceof String s ? s : "");
            out.add(c);
        }
        return out;
    }

    public Map<String, Object> getLikeStatus(String reviewId, String userId) {
        int count = reviewLikeRepository.countByReviewId(reviewId);
        boolean isLiked = userId != null && reviewLikeRepository.existsByReviewIdAndUserId(reviewId, userId);
        return Map.of("count", count, "isLiked", isLiked);
    }

    @Transactional
    public Map<String, Object> toggleLike(String reviewId, String userId) {
        boolean isLiked = reviewLikeRepository.existsByReviewIdAndUserId(reviewId, userId);
        if (isLiked) { reviewLikeRepository.deleteByReviewIdAndUserId(reviewId, userId); }
        else { reviewLikeRepository.save(PeerReviewLikeEntity.builder().reviewId(reviewId).userId(userId).build()); }
        return getLikeStatus(reviewId, userId);
    }

    void updateEssayStats(String essayId) {
        int count = reviewRepository.countSubmittedByEssayId(essayId);
        int avg = (int) Math.round(reviewRepository.avgScoreByEssayId(essayId));
        essayRepository.updateStats(essayId, count, avg);
    }

    private int getInt(Map<String, Object> map, String key, int def) {
        Object v = map.get(key);
        if (v instanceof Number n) return n.intValue();
        return def;
    }
}
