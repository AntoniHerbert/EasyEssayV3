package com.easyessay.domain.explore.service;

import com.easyessay.domain.explore.entity.*;
import com.easyessay.domain.explore.repository.*;
import com.easyessay.exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExploreService {

    private final ExploreItemRepository itemRepo;
    private final ExploreLikeRepository likeRepo;
    private final ExploreSaveRepository saveRepo;

    public Map<String, Object> getFeed(String userId, String itemType, String authorId, int limit,
                                        String cursorStr, String search) {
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

        List<ExploreItemEntity> items = itemRepo.findFiltered(itemType, authorId, search, cursor, PageRequest.of(0, limit));
        List<Map<String, Object>> enriched = enrichItems(items, userId);

        String nextCursor = null;
        if (items.size() == limit && !items.isEmpty()) {
            nextCursor = items.get(items.size() - 1).getCreatedAt()
                    .truncatedTo(java.time.temporal.ChronoUnit.SECONDS).format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", enriched);
        result.put("nextCursor", nextCursor);
        return result;
    }

    public List<Map<String, Object>> getSavedItems(String userId) {
        List<ExploreSaveEntity> saves = saveRepo.findByUserId(userId);
        if (saves.isEmpty()) return List.of();
        List<String> ids = saves.stream().map(ExploreSaveEntity::getExploreItemId).toList();
        List<ExploreItemEntity> items = new ArrayList<>(itemRepo.findByIdIn(ids));
        items.sort(Comparator.comparing(ExploreItemEntity::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return enrichItems(items, userId);
    }

    public Map<String, Object> getItem(String id, String userId) {
        ExploreItemEntity item = itemRepo.findById(id).orElseThrow(() -> AppException.notFound("Item not found"));
        boolean isLiked = userId != null && likeRepo.existsByExploreItemIdAndUserId(id, userId);
        boolean isSaved = userId != null && saveRepo.existsByExploreItemIdAndUserId(id, userId);

        Map<String, Object> map = toMap(item);
        map.put("isLiked", isLiked);
        map.put("isSaved", isSaved);
        return map;
    }

    @Transactional
    public ExploreItemEntity createItem(String authorId, String authorName, String type, String title,
                                         String subtitle, Map<String, Object> payload, String language) {
        return itemRepo.save(ExploreItemEntity.builder()
                .type(type).title(title).subtitle(subtitle).authorId(authorId).authorName(authorName)
                .payload(payload).isFeatured(false).language(language != null ? language : "pt").build());
    }

    @Transactional
    public void deleteItem(String id, String userId) {
        ExploreItemEntity item = itemRepo.findById(id).orElseThrow(() -> new AppException(org.springframework.http.HttpStatus.INTERNAL_SERVER_ERROR, "Failed to delete item"));
        if (!item.getAuthorId().equals(userId)) throw AppException.forbidden("Unauthorized");
        itemRepo.delete(item);
    }

    @Transactional
    public Map<String, Object> toggleLike(String itemId, String userId) {
        boolean isLiked = likeRepo.existsByExploreItemIdAndUserId(itemId, userId);
        if (isLiked) {
            likeRepo.deleteByExploreItemIdAndUserId(itemId, userId);
            itemRepo.updateCounts(itemId, -1, 0);
        } else {
            likeRepo.save(ExploreLikeEntity.builder().exploreItemId(itemId).userId(userId).build());
            itemRepo.updateCounts(itemId, 1, 0);
        }
        return Map.of("isLiked", !isLiked);
    }

    @Transactional
    public Map<String, Object> toggleSave(String itemId, String userId) {
        boolean isSaved = saveRepo.existsByExploreItemIdAndUserId(itemId, userId);
        if (isSaved) {
            saveRepo.deleteByExploreItemIdAndUserId(itemId, userId);
            itemRepo.updateCounts(itemId, 0, -1);
        } else {
            saveRepo.save(ExploreSaveEntity.builder().exploreItemId(itemId).userId(userId).build());
            itemRepo.updateCounts(itemId, 0, 1);
        }
        return Map.of("isSaved", !isSaved);
    }

    private List<Map<String, Object>> enrichItems(List<ExploreItemEntity> items, String userId) {
        if (items.isEmpty()) return List.of();

        Set<String> likedSet = new HashSet<>();
        Set<String> savedSet = new HashSet<>();

        if (userId != null && !userId.isEmpty()) {
            List<String> ids = items.stream().map(ExploreItemEntity::getId).toList();
            likedSet = likeRepo.findByUserIdAndExploreItemIdIn(userId, ids)
                    .stream().map(ExploreLikeEntity::getExploreItemId).collect(Collectors.toSet());
            savedSet = saveRepo.findByUserIdAndExploreItemIdIn(userId, ids)
                    .stream().map(ExploreSaveEntity::getExploreItemId).collect(Collectors.toSet());
        }

        Set<String> finalLikedSet = likedSet;
        Set<String> finalSavedSet = savedSet;
        return items.stream().map(item -> {
            Map<String, Object> map = toMap(item);
            map.put("isLiked", finalLikedSet.contains(item.getId()));
            map.put("isSaved", finalSavedSet.contains(item.getId()));
            return map;
        }).toList();
    }

    private Map<String, Object> toMap(ExploreItemEntity item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", item.getId()); map.put("type", item.getType()); map.put("title", item.getTitle());
        map.put("subtitle", item.getSubtitle()); map.put("authorId", item.getAuthorId());
        map.put("authorName", item.getAuthorName()); map.put("payload", item.getPayload());
        map.put("likesCount", item.getLikesCount()); map.put("savesCount", item.getSavesCount());
        map.put("isFeatured", item.isFeatured()); map.put("createdAt", item.getCreatedAt());
        map.put("language", item.getLanguage());
        return map;
    }
}
