package com.breakuphelperai.service;

import com.breakuphelperai.entity.AppUser;
import com.breakuphelperai.repository.AppUserRepository;
import com.breakuphelperai.repository.HealingLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AiCoachService {

    @Value("${gemini.api.key}")
    private String apiKey;

    @Value("${gemini.api.url}")
    private String apiUrl;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private HealingLogRepository logRepository;

    private final RestClient restClient = RestClient.create();

    private static final String LANGUAGE_RULE =
            "STRICT LANGUAGE & FORMATTING RULES:\n" +
                    "1. Look ONLY at the user's message text to detect the language:\n" +
                    "   - If the user wrote in English grammar/words, reply in 100% pure English ONLY. Do NOT mix any Telugu, Hindi, or other words.\n" +
                    "   - If the user wrote in Telugu words using English letters (e.g., 'ela marchipovali', 'naku badha ga undi'), reply in Telugu using English letters.\n" +
                    "   - If the user wrote in Telugu script (తెలుగు), reply strictly in Telugu script.\n" +
                    "   - If the user wrote in Hindi or Hinglish, reply in that exact same style and script.\n" +
                    "2. Do NOT use markdown asterisks like *word* or **word** because the UI displays plain text.";

    // 1. Panic / Urge Shield
    public Map<String, Object> triggerUrgeShield(Long userId, String urgeReason) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        long streak = logRepository.countByUserIdAndNoContactMaintainedTrue(userId);

        String prompt = String.format(
                "%s\n\nYou are a calm, empathetic, grounded breakup recovery coach helping %s. " +
                        "They have maintained %d days of No-Contact toward their %d-day goal. " +
                        "Right now they are having a strong urge to contact their ex because: '%s'. " +
                        "Give a supportive, direct response in 3 short parts:\n" +
                        "1) Validate the feeling without judgment (2 sentences),\n" +
                        "2) Remind them why breaking their %d-day streak right now won't bring the relief they want (2 sentences),\n" +
                        "3) One immediate 5-minute physical grounding action they can do right now.",
                LANGUAGE_RULE, user.getName(), streak, user.getTargetNoContactDays(), urgeReason, streak
        );

        String aiReply = callGeminiApi(prompt);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", userId);
        response.put("currentStreak", streak);
        response.put("mode", "PANIC_URGE_SHIELD");
        response.put("coachResponse", aiReply);
        return response;
    }

    // 2. Daily Empathy Coach
    public Map<String, Object> getCoachingAdvice(Long userId, int currentMood, String userMessage) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        long streak = logRepository.countByUserIdAndNoContactMaintainedTrue(userId);

        String prompt = String.format(
                "%s\n\nYou are an empathetic, practical breakup recovery mentor talking to %s. " +
                        "Current No-Contact streak: %d days. Today's mood score: %d/5. " +
                        "They shared: '%s'. " +
                        "Respond warmly like a supportive friend—acknowledge their progress, offer one grounded perspective shift, " +
                        "and suggest one small positive focus for today. Keep it concise (under 150 words).",
                LANGUAGE_RULE, user.getName(), streak, currentMood, userMessage
        );

        String aiReply = callGeminiApi(prompt);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", userId);
        response.put("currentStreak", streak);
        response.put("mode", "DAILY_EMPATHY_COACH");
        response.put("coachResponse", aiReply);
        return response;
    }

    // 3. Story Listener & Clarity Coach (Full Story -> What Happened, Why, What To Do Next)
    public Map<String, Object> analyzeBreakupStory(Long userId, String fullStory, String biggestQuestion) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        long streak = logRepository.countByUserIdAndNoContactMaintainedTrue(userId);

        String prompt = String.format(
                "%s\n\nYou are a deeply empathetic, perceptive, and grounded breakup recovery counselor listening to %s's full story. " +
                        "They are currently on Day %d of No-Contact toward a %d-day goal.\n\n" +
                        "Here is what happened in their words:\n\"%s\"\n\n" +
                        "Their biggest lingering question or pain point:\n\"%s\"\n\n" +
                        "Respond warmly and honestly in 3 clear sections (matching the user's language and script):\n" +
                        "1) **What Happened & Emotional Validation:** Reflect back the core of their story so they feel genuinely heard without blaming themselves unfairly.\n" +
                        "2) **Understanding the 'Why':** Offer a grounded, realistic perspective on why things unfolded or ended this way (attachment dynamics, timing, family/external pressure, or compatibility—without false hope).\n" +
                        "3) **What To Do Next (Actionable Healing Plan):** Give 3 concrete, realistic steps they can take over the next 7 days to protect their peace and move forward.",
                LANGUAGE_RULE, user.getName(), streak, user.getTargetNoContactDays(), fullStory, biggestQuestion
        );

        String aiReply = callGeminiApi(prompt);

        Map<String, Object> response = new HashMap<>();
        response.put("userId", userId);
        response.put("currentStreak", streak);
        response.put("mode", "STORY_CLARITY_COACH");
        response.put("coachResponse", aiReply);
        return response;
    }

    private String callGeminiApi(String promptText) {
        Map<String, Object> part = Map.of("text", promptText);
        Map<String, Object> content = Map.of("parts", List.of(part));
        Map<String, Object> requestBody = Map.of("contents", List.of(content));

        try {
            Map<?, ?> response = restClient.post()
                    .uri(apiUrl + "?key=" + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);

            List<?> candidates = (List<?>) response.get("candidates");
            Map<?, ?> firstCandidate = (Map<?, ?>) candidates.get(0);
            Map<?, ?> responseContent = (Map<?, ?>) firstCandidate.get("content");
            List<?> parts = (List<?>) responseContent.get("parts");
            Map<?, ?> firstPart = (Map<?, ?>) parts.get(0);

            return firstPart.get("text").toString();

        } catch (Exception e) {
            throw new RuntimeException("Gemini API call failed: " + e.getMessage());
        }
    }
}