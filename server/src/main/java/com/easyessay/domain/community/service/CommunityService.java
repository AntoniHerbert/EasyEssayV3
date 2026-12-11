package com.easyessay.domain.community.service;

import com.easyessay.domain.community.entity.*;
import com.easyessay.domain.community.repository.*;
import com.easyessay.domain.essay.entity.EssayEntity;
import com.easyessay.domain.essay.repository.EssayRepository;
import com.easyessay.domain.essay.repository.PeerReviewRepository;
import com.easyessay.domain.user.entity.UserProfileEntity;
import com.easyessay.domain.user.repository.UserProfileRepository;
import com.easyessay.domain.user.repository.UserRepository;
import com.easyessay.exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class CommunityService {

    private final CommunityRepository communityRepo;
    private final CommunityMemberRepository memberRepo;
    private final CommunityTopicRepository topicRepo;
    private final TopicSubmissionRepository submissionRepo;
    private final JoinRequestRepository joinRequestRepo;
    private final UserRepository userRepo;
    private final UserProfileRepository profileRepo;
    private final EssayRepository essayRepo;
    private final PeerReviewRepository reviewRepo;

    public Map<String, Object> getCommunities(String search, String userIdFilter, String cursorStr, int limit, String currentUserId) {
        if (limit == 0) limit = 20;
        String cursor = null;
        if (cursorStr != null && !cursorStr.isEmpty()) {
            try {
                OffsetDateTime.parse(cursorStr);
                cursor = cursorStr;
            } catch (Exception ignored) {
                cursor = null;
            }
        }
        List<CommunityEntity> communities;
        if (userIdFilter != null && !userIdFilter.isEmpty()) {
            communities = communityRepo.findFilteredByMember(search, userIdFilter, cursor, PageRequest.of(0, limit));
        } else {
            communities = communityRepo.findFiltered(search, cursor, PageRequest.of(0, limit));
        }
        List<Map<String, Object>> enriched = communities.stream().map(c -> enrichCommunity(c, currentUserId)).toList();

        String nextCursor = null;
        if (communities.size() == limit) nextCursor = communities.get(communities.size() - 1).getCreatedAt()
                .truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("data", enriched);
        result.put("nextCursor", nextCursor);
        return result;
    }

    public Map<String, Object> getCommunity(String id, String currentUserId) {
        CommunityEntity c = communityRepo.findById(id).orElseThrow(() -> AppException.notFound("Community not found"));
        return enrichCommunity(c, currentUserId);
    }

    @Transactional
    public Map<String, Object> createCommunity(String userId, String name, String description, Boolean isPublic) {
        String displayName = profileRepo.findByUserId(userId).map(UserProfileEntity::getDisplayName).orElse("Unknown");
        String username = userRepo.findById(userId).map(u -> u.getUsername()).orElse("unknown");
        String code = generateCode();
        if (isPublic == null) isPublic = true;

        CommunityEntity community = CommunityEntity.builder()
                .name(name).description(description).leaderId(userId).leaderName(displayName).code(code).isPublic(isPublic)
                .memberCount(2).build();
        community = communityRepo.save(community);
        memberRepo.save(CommunityMemberEntity.builder().communityId(community.getId()).userId(userId).username(username).role("leader").build());
        return enrichCommunity(community, userId);
    }

    @Transactional
    public CommunityEntity updateCommunity(String id, String userId, String name, String description, Boolean isPublic) {
        CommunityEntity c = communityRepo.findById(id).orElseThrow(() -> AppException.notFound("Not found"));
        if (!c.getLeaderId().equals(userId)) throw AppException.forbidden("Only the leader can update the community");
        if (name != null) c.setName(name);
        if (description != null) c.setDescription(description);
        if (isPublic != null) c.setPublic(isPublic);
        return communityRepo.save(c);
    }

    @Transactional
    public void deleteCommunity(String id, String userId) {
        CommunityEntity c = communityRepo.findById(id).orElseThrow(() -> AppException.notFound("Not found"));
        if (!c.getLeaderId().equals(userId)) throw AppException.forbidden("Only the leader can delete");
        communityRepo.delete(c);
    }

    public List<CommunityMemberEntity> getMembers(String communityId) { return memberRepo.findByCommunityId(communityId); }

    public List<Map<String, Object>> getUserCommunities(String userId) {
        return memberRepo.findByUserId(userId).stream().map(m -> {
            CommunityEntity c = communityRepo.findById(m.getCommunityId()).orElse(null);
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", m.getId()); map.put("communityId", m.getCommunityId()); map.put("userId", m.getUserId());
            map.put("username", m.getUsername()); map.put("role", m.getRole()); map.put("joinedAt", m.getJoinedAt());
            map.put("community", c);
            return map;
        }).toList();
    }

    @Transactional
    public Map<String, Object> joinCommunity(String communityId, String userId) {
        CommunityEntity c = communityRepo.findById(communityId).orElseThrow(() -> AppException.notFound("Community not found"));
        if (memberRepo.findByCommunityIdAndUserId(communityId, userId).isPresent()) throw AppException.badRequest("Already a member");
        String username = userRepo.findById(userId).map(u -> u.getUsername()).orElse("unknown");

        if (!c.isPublic()) {
            var existing = joinRequestRepo.findByCommunityIdAndUserId(communityId, userId);
            if (existing.isPresent() && "pending".equals(existing.get().getStatus())) throw AppException.badRequest("Join request pending");
            JoinRequestEntity req = JoinRequestEntity.builder().communityId(communityId).userId(userId).username(username).build();
            req = joinRequestRepo.save(req);
            return Map.of("type", "request", "request", req);
        }

        CommunityMemberEntity member = memberRepo.save(CommunityMemberEntity.builder().communityId(communityId).userId(userId).username(username).build());
        communityRepo.updateMemberCount(communityId, 1);
        return Map.of("type", "member", "member", member);
    }

    @Transactional
    public void leaveCommunity(String communityId, String userId) {
        CommunityEntity c = communityRepo.findById(communityId).orElseThrow(() -> new AppException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Failed to leave"));
        if (c.getLeaderId().equals(userId)) throw AppException.badRequest("Leaders cannot leave. Transfer first.");
        memberRepo.deleteByCommunityIdAndUserId(communityId, userId);
        communityRepo.updateMemberCount(communityId, -1);
    }

    @Transactional
    public void transferLeadership(String communityId, String currentLeaderId, String newLeaderId) {
        CommunityEntity c = communityRepo.findById(communityId).orElseThrow(() -> new AppException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Failed to transfer leadership"));
        if (!c.getLeaderId().equals(currentLeaderId)) throw AppException.forbidden("Forbidden");
        if (memberRepo.findByCommunityIdAndUserId(communityId, newLeaderId).isEmpty()) throw AppException.notFound("New leader must be a member");
        String newName = profileRepo.findByUserId(newLeaderId).map(UserProfileEntity::getDisplayName).orElse("Unknown");
        memberRepo.updateRole(communityId, newLeaderId, "leader");
        memberRepo.updateRole(communityId, currentLeaderId, "member");
        communityRepo.updateLeader(communityId, newLeaderId, newName, OffsetDateTime.now());
    }

    @Transactional
    public CommunityMemberEntity updateMemberRole(String communityId, String requesterId, String targetUserId, String newRole) {
        var requester = memberRepo.findByCommunityIdAndUserId(communityId, requesterId).orElseThrow(() -> AppException.forbidden("Not a member"));
        if (!"leader".equals(requester.getRole())) throw AppException.forbidden("Only leaders can change roles");
        CommunityEntity c = communityRepo.findById(communityId).orElse(null);
        if (c != null && c.getLeaderId().equals(targetUserId) && !"leader".equals(newRole)) throw AppException.badRequest("Cannot demote the community owner");
        memberRepo.updateRole(communityId, targetUserId, newRole);
        return memberRepo.findByCommunityIdAndUserId(communityId, targetUserId).orElseThrow(() -> AppException.notFound("Member not found"));
    }

    public List<JoinRequestEntity> getJoinRequests(String communityId, String userId) {
        CommunityEntity c = communityRepo.findById(communityId).orElseThrow(() -> new AppException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Failed to fetch requests"));
        if (!c.getLeaderId().equals(userId)) throw AppException.forbidden("Forbidden");
        return joinRequestRepo.findByCommunityIdOrderByCreatedAtDesc(communityId).stream()
                .filter(r -> "pending".equals(r.getStatus())).toList();
    }

    public List<JoinRequestEntity> getUserPendingRequests(String userId) { return joinRequestRepo.findByUserIdAndStatusOrderByCreatedAtDesc(userId, "pending"); }

    @Transactional
    public Map<String, Object> respondJoinRequest(String communityId, String leaderId, String requestId, String action) {
        CommunityEntity c = communityRepo.findById(communityId).orElseThrow(() -> new AppException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Failed to respond"));
        if (!c.getLeaderId().equals(leaderId)) throw AppException.forbidden("Forbidden");
        JoinRequestEntity req = joinRequestRepo.findById(requestId).orElseThrow(() -> AppException.notFound("Request not found"));

        if ("reject".equals(action)) {
            req.setStatus("rejected"); req.setRespondedById(leaderId); req.setRespondedAt(OffsetDateTime.now());
            req = joinRequestRepo.save(req);
            return Map.of("request", req);
        }

        req.setStatus("approved"); req.setRespondedById(leaderId); req.setRespondedAt(OffsetDateTime.now());
        req = joinRequestRepo.save(req);

        if (memberRepo.findByCommunityIdAndUserId(communityId, req.getUserId()).isPresent()) {
            var existing = memberRepo.findByCommunityIdAndUserId(communityId, req.getUserId()).get();
            return Map.of("request", req, "member", existing);
        }

        CommunityMemberEntity member = memberRepo.save(CommunityMemberEntity.builder().communityId(communityId).userId(req.getUserId()).username(req.getUsername()).build());
        communityRepo.updateMemberCount(communityId, 1);
        return Map.of("request", req, "member", member);
    }

    public CommunityTopicEntity getTopic(String topicId) { return topicRepo.findById(topicId).orElseThrow(() -> AppException.notFound("Topic not found")); }
    public List<CommunityTopicEntity> getCommunityTopics(String communityId) { return topicRepo.findByCommunityIdOrderByCreatedAtDesc(communityId); }

    @Transactional
    public CommunityTopicEntity createTopic(String userId, String communityId, String title, String description, Boolean isActive, OffsetDateTime deadline) {
        var member = memberRepo.findByCommunityIdAndUserId(communityId, userId).orElseThrow(() -> AppException.forbidden("Only leaders can create topics"));
        if (!"leader".equals(member.getRole())) throw AppException.forbidden("Only leaders can create topics");
        String displayName = profileRepo.findByUserId(userId).map(UserProfileEntity::getDisplayName).orElse("Unknown");
        boolean active = isActive == null || isActive;
        return topicRepo.save(CommunityTopicEntity.builder().communityId(communityId).title(title).description(description).createdById(userId).createdByName(displayName).deadline(deadline).isActive(active).build());
    }

    @Transactional
    public CommunityTopicEntity updateTopic(String topicId, String userId, String title, String description, Boolean isActive, OffsetDateTime deadline) {
        CommunityTopicEntity topic = topicRepo.findById(topicId).orElseThrow(() -> AppException.notFound("Topic not found"));
        var member = memberRepo.findByCommunityIdAndUserId(topic.getCommunityId(), userId).orElseThrow(() -> AppException.forbidden("Not a member"));
        if (!"leader".equals(member.getRole())) throw AppException.forbidden("Only leaders can update topics");
        if (title != null) topic.setTitle(title);
        if (description != null) topic.setDescription(description);
        if (isActive != null) topic.setActive(isActive);
        if (deadline != null) topic.setDeadline(deadline);
        return topicRepo.save(topic);
    }

    public List<Map<String, Object>> getTopicSubmissions(String contextId, String source) {
        List<TopicSubmissionEntity> subs = submissionRepo.findByContextAndSource(contextId, source);

        String leaderID = null;
        if ("community".equals(source)) {
            var topic = topicRepo.findById(contextId).orElse(null);
            if (topic != null) {
                var community = communityRepo.findById(topic.getCommunityId()).orElse(null);
                if (community != null) leaderID = community.getLeaderId();
            }
        }

        String finalLeaderID = leaderID;
        return subs.stream().map(s -> {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", s.getId()); map.put("essayId", s.getEssayId()); map.put("userId", s.getUserId());
            map.put("username", s.getUsername()); map.put("source", s.getSource());
            map.put("topicId", s.getTopicId()); map.put("exploreContentId", s.getExploreContentId());
            boolean isReviewed = s.isReviewed();
            if (!isReviewed && finalLeaderID != null) {
                isReviewed = reviewRepo.existsByEssayIdAndReviewerId(s.getEssayId(), finalLeaderID);
            }
            map.put("isReviewed", isReviewed); map.put("reviewedById", s.getReviewedById());
            map.put("reviewedAt", s.getReviewedAt()); map.put("createdAt", s.getCreatedAt());
            EssayEntity essay = essayRepo.findById(s.getEssayId()).orElse(null);
            map.put("essay", essay != null ? Map.of("id", essay.getId(), "title", essay.getTitle(), "wordCount", essay.getWordCount()) : null);
            return map;
        }).toList();
    }

    @Transactional
    public Map<String, Object> createSubmission(String userId, String contextId, String source,
                                                  String essayTitle, String essayContent) {
        if ("community".equals(source)) {
            var topic = topicRepo.findById(contextId).orElseThrow(() -> new AppException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Failed to submit"));
            if (!topic.isActive()) throw AppException.badRequest("Topic closed");
            if (memberRepo.findByCommunityIdAndUserId(topic.getCommunityId(), userId).isEmpty()) throw AppException.forbidden("Not a member");
        }
        if (submissionRepo.findByContextUserAndSource(contextId, userId, source).isPresent()) throw AppException.badRequest("Already submitted");
        String username = userRepo.findById(userId).map(u -> u.getUsername()).orElse("unknown");

        String displayName = profileRepo.findByUserId(userId).map(UserProfileEntity::getDisplayName).orElse("Unknown");
        String authorName = "Unknown".equals(displayName) ? "Anonymous" : displayName;
        int wordCount = essayContent.isEmpty() ? 0 : essayContent.getBytes(java.nio.charset.StandardCharsets.UTF_8).length / 5;
        EssayEntity essay = essayRepo.save(EssayEntity.builder().title(essayTitle).content(essayContent).authorId(userId)
                .authorName(authorName).wordCount(wordCount).isPublic(true).isAnalyzed(false).build());
        String finalEssayId = essay.getId();
        Map<String, Object> essayData = new LinkedHashMap<>();
        essayData.put("id", essay.getId());
        essayData.put("title", essayTitle);
        essayData.put("wordCount", wordCount);

        TopicSubmissionEntity sub = TopicSubmissionEntity.builder().essayId(finalEssayId).userId(userId).username(username).source(source)
                .topicId("community".equals(source) ? contextId : null)
                .exploreContentId("explore".equals(source) ? contextId : null).build();
        sub = submissionRepo.save(sub);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", sub.getId()); result.put("essayId", sub.getEssayId()); result.put("userId", sub.getUserId());
        result.put("username", sub.getUsername()); result.put("source", sub.getSource());
        result.put("topicId", sub.getTopicId()); result.put("exploreContentId", sub.getExploreContentId());
        result.put("isReviewed", sub.isReviewed()); result.put("reviewedById", sub.getReviewedById());
        result.put("reviewedAt", sub.getReviewedAt()); result.put("createdAt", sub.getCreatedAt());
        result.put("essay", essayData);
        return result;
    }

    @Transactional
    public TopicSubmissionEntity markSubmissionReviewed(String submissionId, String reviewerId) {
        TopicSubmissionEntity sub = submissionRepo.findById(submissionId).orElseThrow(() -> AppException.notFound("Not found"));
        sub.setReviewed(true); sub.setReviewedById(reviewerId); sub.setReviewedAt(OffsetDateTime.now());
        return submissionRepo.save(sub);
    }

    private Map<String, Object> enrichCommunity(CommunityEntity c, String userId) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", c.getId()); map.put("code", c.getCode()); map.put("name", c.getName());
        map.put("description", c.getDescription()); map.put("leaderId", c.getLeaderId());
        map.put("leaderName", c.getLeaderName()); map.put("memberCount", c.getMemberCount());
        map.put("isPublic", c.isPublic()); map.put("createdAt", c.getCreatedAt()); map.put("updatedAt", c.getUpdatedAt());

        boolean isMember = false, isLeader = false, hasPending = false;
        if (userId != null && !userId.isEmpty()) {
            if (c.getLeaderId().equals(userId)) { isLeader = true; isMember = true; }
            else if (memberRepo.findByCommunityIdAndUserId(c.getId(), userId).isPresent()) { isMember = true; }
            else {
                var req = joinRequestRepo.findByCommunityIdAndUserId(c.getId(), userId);
                if (req.isPresent() && "pending".equals(req.get().getStatus())) hasPending = true;
            }
        }
        map.put("isMember", isMember); map.put("isLeader", isLeader); map.put("hasPendingRequest", hasPending);
        return map;
    }

    private String generateCode() {
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        StringBuilder sb = new StringBuilder(6);
        for (int i = 0; i < 6; i++) sb.append(chars.charAt(ThreadLocalRandom.current().nextInt(chars.length())));
        return sb.toString();
    }
}
