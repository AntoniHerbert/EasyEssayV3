package com.easyessay.domain.essay.service;

import com.easyessay.domain.essay.entity.EssayEntity;
import com.easyessay.domain.essay.entity.PeerReviewEntity;
import com.easyessay.domain.essay.repository.EssayRepository;
import com.easyessay.domain.essay.repository.PeerReviewRepository;
import com.easyessay.exception.AppException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.NullNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AIService {

    private final EssayRepository essayRepository;
    private final PeerReviewRepository reviewRepository;
    private final ReviewService reviewService;
    private final ObjectMapper objectMapper;
    private final org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    @Value("${app.ai.api-key}") private String apiKey;
    @Value("${app.ai.base-url}") private String baseUrl;
    @Value("${app.ai.model}") private String model;
    @Value("${app.ai.use-real-ai}") private boolean useRealAi;

    private String resolveApiKey() {
        String xai = System.getenv("XAI_API_KEY");
        if (xai != null && !xai.isEmpty()) return xai;
        return apiKey;
    }

    private boolean resolveUseRealAi() {
        return "true".equals(System.getenv("USE_REAL_AI")) || "production".equals(System.getenv("NODE_ENV"));
    }

    @Transactional
    public PeerReviewEntity analyzeEssay(String essayId, String language) {
        return doAnalyze(essayId, language);
    }

    private PeerReviewEntity doAnalyze(String essayId, String language) {
        EssayEntity essay = essayRepository.findById(essayId).orElseThrow(() -> AppException.notFound("Essay not found"));
        Map<String, Object> result = fetchReviewData(essay, language);

        boolean isOffensive = Boolean.TRUE.equals(result.get("isOffensive"));
        if (isOffensive) {
            essay.setPublic(false); essay.setAnalyzed(true); essayRepository.save(essay);
        } else {
            essay.setPublic(true); essay.setAnalyzed(true); essayRepository.save(essay);
        }

        return saveReview(essayId, result, isOffensive);
    }

    @Async
    public void analyzeEssayAsync(String essayId, String language) {
        try { transactionTemplate.executeWithoutResult(s -> doAnalyze(essayId, language)); }
        catch (Exception e) { log.error("[AIService] Background analysis failed for {}: {}", essayId, e.getMessage()); }
    }

    public Map<String, Object> batchAnalyze() {
        List<EssayEntity> essays = essayRepository.findFiltered(true, null, null, null, null, null, null, null, org.springframework.data.domain.PageRequest.of(0, 10000));
        int total = essays.size(), success = 0, failed = 0, skipped = 0;
        for (EssayEntity e : essays) {
            if (reviewRepository.findByEssayIdAndReviewerId(e.getId(), "AI").isPresent()) { skipped++; continue; }
            try { transactionTemplate.executeWithoutResult(s -> doAnalyze(e.getId(), "pt-BR")); success++; }
            catch (Exception ex) { log.error("[AIService] Batch failed for {}: {}", e.getId(), ex.getMessage()); failed++; }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("message", "Batch analysis complete");
        result.put("total", total); result.put("success", success);
        result.put("failed", failed); result.put("skipped", skipped);
        return result;
    }

    private PeerReviewEntity saveReview(String essayId, Map<String, Object> data, boolean isOffensive) {
        String comment;
        if (isOffensive) {
            String reason = data.get("offenseReason") != null ? data.get("offenseReason").toString() : "Violação de diretrizes.";
            comment = "⚠️ CONTEÚDO SINALIZADO: Esta redação foi identificada como ofensiva ou imprópria.\n\nMotivo: " + reason;
        } else {
            comment = "Análise automática da IA.";
        }
        var existing = reviewRepository.findByEssayIdAndReviewerId(essayId, "AI");
        boolean isUpdate = existing.isPresent();
        PeerReviewEntity review = isUpdate
                ? existing.get()
                : PeerReviewEntity.builder().essayId(essayId).reviewerId("AI").build();
        review.setGrammarScore(getInt(data, "grammarScore")); review.setStyleScore(getInt(data, "styleScore"));
        review.setClarityScore(getInt(data, "clarityScore")); review.setStructureScore(getInt(data, "structureScore"));
        review.setContentScore(getInt(data, "contentScore")); review.setResearchScore(getInt(data, "researchScore"));
        review.setOverallScore(isOffensive ? 0 : getInt(data, "overallScore"));

        List<Map<String, Object>> corrections = (List<Map<String, Object>>) data.get("corrections");
        List<Map<String, Object>> rubricScores = (List<Map<String, Object>>) data.get("rubricScores");
        boolean hasCorrections = corrections != null && !corrections.isEmpty();
        boolean hasRubric = rubricScores != null && !rubricScores.isEmpty();
        if (isUpdate) {
            if (hasCorrections) review.setCorrections(corrections);
            if (hasRubric) review.setRubricScores(rubricScores);
        } else {
            review.setCorrections(hasCorrections ? corrections : new ArrayList<>());
            review.setRubricScores(hasRubric ? rubricScores : null);
        }
        review.setReviewComment(comment); review.setSubmitted(true);
        review = reviewRepository.save(review);
        reviewService.updateEssayStats(essayId);
        return review;
    }

    private Map<String, Object> fetchReviewData(EssayEntity essay, String language) {
        if (!resolveUseRealAi()) {
            log.info("[AIService] Using Mock AI..."); return getMockData();
        }
        try { return callAiApi(essay, language); }
        catch (Exception e) { log.warn("[AIService] AI API failed, falling back to mock: {}", e.getMessage()); return getMockData(); }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> callAiApi(EssayEntity essay, String language) {
        try {
            String targetLangName = switch (language != null ? language : "") {
                case "en" -> "English";
                case "es" -> "Spanish";
                case "fr" -> "French";
                default -> "Portuguese (Português do Brasil)";
            };

            String essayType = essay.getEssayType() != null && !essay.getEssayType().isEmpty()
                    ? essay.getEssayType() : "argumentative";

            boolean hasCustomRubric = essay.getRubric() != null && !essay.getRubric().isEmpty();
            StringBuilder rubricInstructions = new StringBuilder();
            List<String> categoriesList = new ArrayList<>();

            if (hasCustomRubric) {
                rubricInstructions.append("Evaluate based strictly on these CUSTOM categories:\n");
                for (Map<String, Object> cat : essay.getRubric()) {
                    String name = cat.get("name") != null ? cat.get("name").toString() : "";
                    int maxScore = 200;
                    if (cat.get("maxScore") instanceof Number n && n.intValue() > 0) {
                        maxScore = n.intValue();
                    }
                    String desc = cat.get("description") != null ? cat.get("description").toString() : "";
                    rubricInstructions.append(String.format("- \"%s\" (Max %d pts): %s\n", name, maxScore, desc));
                    categoriesList.add(name);
                }
            } else {
                rubricInstructions.append("""
                    Evaluate based on these STANDARD categories (Max 200 pts each):
                        - grammar (Grammar & Mechanics)
                        - style (Style & Voice)
                        - clarity (Clarity & Flow)
                        - structure (Structure & Organization)
                        - content (Content & Ideas)
                        - research (Research & Evidence)""");
                categoriesList.addAll(Arrays.asList("grammar", "style", "clarity", "structure", "content", "research"));
            }

            String systemPrompt = String.format("""
                You are an expert writing tutor analyzing a(n) "%s" essay.
                
                ADAPT YOUR FEEDBACK TO THE GENRE:
                - If "narrative" or "descriptive": Focus on imagery, storytelling, character development, and emotional impact.
                - If "argumentative" or "persuasive": Focus on thesis statement, logic, evidence, and rhetoric.
                - If "analytical" or "expository": Focus on clarity, objectivity, and depth of analysis.
                - If "reflective": Focus on personal insight and connection.
                
                LANGUAGE INSTRUCTIONS:
                - **All comments and feedback text MUST be in %s.**
                - **JSON Keys and Category Names MUST remain in English (matching the rubric provided).**
                - Even if the essay is written in a different language, explain the corrections in %s.
                
                MODERATION GUIDE:
                - Check for hate speech, explicit violence, etc. Set "isOffensive" to true if found.
                
                SCORING GUIDE:
                %s
                
                CORRECTIONS GUIDE:
                - Identify specific issues relevant to the "%s" genre.
                - "category" field in corrections must match one of: %s.
                - For 'exactQuote', copy the text exactly from the user input.
                
                OUTPUT JSON FORMAT:
                {
                  "scores": [
                    { "categoryName": "string (must match rubric)", "score": 0, "feedback": "short specific feedback string" }
                  ],
                  "isOffensive": false,
                  "offenseReason": null,
                  "corrections": [
                    { "category": "string", "exactQuote": "string", "comment": "string" }
                  ]
                }""", essayType, targetLangName, targetLangName, rubricInstructions.toString(), essayType, String.join(", ", categoriesList));

            String userPrompt = String.format("Title: %s\n\nEssay Content:\n%s", essay.getTitle(), essay.getContent());

            String envAiModel = System.getenv("AI_MODEL");
            String actualModel = (envAiModel != null && !envAiModel.isBlank()) ? envAiModel : "grok-2-latest";

            String requestBody = objectMapper.writeValueAsString(Map.of(
                    "model", actualModel, "temperature", 0.2,
                    "messages", List.of(Map.of("role", "system", "content", systemPrompt), Map.of("role", "user", "content", userPrompt)),
                    "response_format", Map.of("type", "json_object")));

            String actualApiKey = resolveApiKey();
            if (actualApiKey == null || actualApiKey.isEmpty()) {
                throw new IllegalStateException("XAI_API_KEY não está configurada");
            }
            String actualBaseUrl = (baseUrl != null && !baseUrl.isEmpty()) ? baseUrl : "https://api.openai.com/v1";

            HttpClient client = HttpClient.newHttpClient();
            HttpRequest request = HttpRequest.newBuilder().uri(URI.create(actualBaseUrl + "/chat/completions"))
                    .header("Content-Type", "application/json").header("Authorization", "Bearer " + actualApiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody)).build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 400) {
                throw new IllegalStateException("falha ao chamar Grok: HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode contentNode = root.at("/choices/0/message/content");
            String content = contentNode.isTextual() ? contentNode.textValue() : "";
            if (content.isEmpty()) {
                throw new IllegalStateException("IA retornou resposta vazia");
            }
            JsonNode aiResp = objectMapper.readTree(content);
            if (aiResp == null || aiResp.isNull() || aiResp.isMissingNode()) {
                aiResp = objectMapper.createObjectNode();
            } else if (!aiResp.isObject()) {
                throw new IllegalStateException("falha ao interpretar JSON da IA: not an object");
            }

            Map<String, Object> result = new LinkedHashMap<>();
            int total = 0;
            Iterable<JsonNode> scores = jsonArray(aiResp, "scores");

            if (hasCustomRubric) {
                List<Map<String, Object>> rubricScores = new ArrayList<>();
                for (JsonNode s : scores) {
                    String categoryName = jsonStr(s, "categoryName");
                    int maxScore = 200;
                    for (Map<String, Object> cat : essay.getRubric()) {
                        String rubricName = cat.get("name") != null ? cat.get("name").toString() : "";
                        if (goEqualFold(rubricName, categoryName)) {
                            if (cat.get("maxScore") instanceof Number n && n.intValue() > 0) {
                                maxScore = n.intValue();
                            }
                            break;
                        }
                    }
                    int score = clamp(jsonInt(s, "score"), 0, maxScore);
                    Map<String, Object> rs = new LinkedHashMap<>();
                    rs.put("categoryName", categoryName);
                    rs.put("score", score);
                    rs.put("maxScore", maxScore);
                    String feedback = jsonStr(s, "feedback");
                    if (!feedback.isEmpty()) rs.put("feedback", feedback);
                    rubricScores.add(rs);
                    total += score;
                }
                result.put("rubricScores", rubricScores);
                result.put("grammarScore", 0); result.put("styleScore", 0);
                result.put("clarityScore", 0); result.put("structureScore", 0);
                result.put("contentScore", 0); result.put("researchScore", 0);
            } else {
                Map<String, Integer> scoreMap = new HashMap<>();
                for (JsonNode s : scores) {
                    String name = jsonStr(s, "categoryName").toLowerCase(Locale.ROOT).split(" ", -1)[0];
                    int score = clamp(jsonInt(s, "score"), 0, 200);
                    scoreMap.put(name, score); total += score;
                }
                result.put("grammarScore", scoreMap.getOrDefault("grammar", 0));
                result.put("styleScore", scoreMap.getOrDefault("style", 0));
                result.put("clarityScore", scoreMap.getOrDefault("clarity", 0));
                result.put("structureScore", scoreMap.getOrDefault("structure", 0));
                result.put("contentScore", scoreMap.getOrDefault("content", 0));
                result.put("researchScore", scoreMap.getOrDefault("research", 0));
                result.put("rubricScores", null);
            }

            result.put("overallScore", total);
            result.put("isOffensive", jsonBool(aiResp, "isOffensive"));
            String offenseReason = jsonStr(aiResp, "offenseReason");
            if (!offenseReason.isEmpty()) {
                result.put("offenseReason", offenseReason);
            }

            List<Map<String, Object>> corrections = new ArrayList<>();
            String essayContent = essay.getContent() != null ? essay.getContent() : "";
            for (JsonNode c : jsonArray(aiResp, "corrections")) {
                String quote = jsonStr(c, "exactQuote");
                int idx = essayContent.indexOf(quote);
                if (idx == -1) {
                    log.info("[Grok] Could not find exact quote: \"{}\"", quote);
                    continue;
                }
                int charIdx = essayContent.codePointCount(0, idx);
                int charLen = quote.codePointCount(0, quote.length());
                Map<String, Object> corr = new LinkedHashMap<>();
                corr.put("category", jsonStr(c, "category"));
                corr.put("selectedText", quote);
                corr.put("textStartIndex", charIdx);
                corr.put("textEndIndex", charIdx + charLen);
                corr.put("comment", jsonStr(c, "comment"));
                corrections.add(corr);
            }
            result.put("corrections", corrections);
            return result;
        } catch (Exception e) { throw new RuntimeException("AI API call failed: " + e.getMessage(), e); }
    }

    private static JsonNode jsonField(JsonNode obj, String name) {
        if (obj == null || !obj.isObject()) return null;
        JsonNode exact = obj.get(name);
        if (exact != null) return exact;
        Iterator<String> it = obj.fieldNames();
        while (it.hasNext()) {
            String k = it.next();
            if (k.equalsIgnoreCase(name)) return obj.get(k);
        }
        return null;
    }

    private static String jsonStr(JsonNode obj, String name) {
        JsonNode n = jsonField(obj, name);
        if (n == null || n.isNull()) return "";
        if (!n.isTextual()) throw new IllegalStateException("cannot unmarshal " + n.getNodeType() + " into string field " + name);
        return n.textValue();
    }

    private static int jsonInt(JsonNode obj, String name) {
        JsonNode n = jsonField(obj, name);
        if (n == null || n.isNull()) return 0;
        if (!n.isIntegralNumber() || !n.canConvertToLong()) throw new IllegalStateException("cannot unmarshal " + n + " into int field " + name);
        long v = n.longValue();
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, v));
    }

    private static boolean jsonBool(JsonNode obj, String name) {
        JsonNode n = jsonField(obj, name);
        if (n == null || n.isNull()) return false;
        if (!n.isBoolean()) throw new IllegalStateException("cannot unmarshal " + n.getNodeType() + " into bool field " + name);
        return n.booleanValue();
    }

    private static Iterable<JsonNode> jsonArray(JsonNode obj, String name) {
        JsonNode n = jsonField(obj, name);
        if (n == null || n.isNull()) return Collections.emptyList();
        if (!n.isArray()) throw new IllegalStateException("cannot unmarshal " + n.getNodeType() + " into slice field " + name);
        List<JsonNode> out = new ArrayList<>();
        for (JsonNode el : n) {
            if (el.isNull()) { out.add(NullNode.getInstance()); continue; }
            if (!el.isObject()) throw new IllegalStateException("cannot unmarshal " + el.getNodeType() + " into struct in " + name);
            out.add(el);
        }
        return out;
    }

    private static boolean goEqualFold(String a, String b) {
        return goFold(a).equals(goFold(b));
    }

    private static String goFold(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == 0x130 || cp == 0x131) sb.appendCodePoint(cp);
            else sb.appendCodePoint(Character.toLowerCase(Character.toUpperCase(cp)));
        }
        return sb.toString();
    }

    private static int clamp(int val, int min, int max) {
        if (val < min) return min;
        if (val > max) return max;
        return val;
    }

    private Map<String, Object> getMockData() {
        return Map.of("grammarScore", 85, "styleScore", 90, "clarityScore", 80, "structureScore", 85,
                "contentScore", 90, "researchScore", 80, "overallScore", 510, "isOffensive", false,
                "corrections", List.of(Map.of("category", "grammar", "selectedText", "mock",
                        "textStartIndex", 0, "textEndIndex", 4, "comment", "Isto é uma correção simulada pelo sistema AI.")),
                "rubricScores", Collections.emptyList());
    }

    private int getInt(Map<String, Object> m, String k) { Object v = m.get(k); return v instanceof Number n ? n.intValue() : 0; }
}
