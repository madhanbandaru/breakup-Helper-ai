package com.breakuphelperai.controller;

import com.breakuphelperai.service.AiCoachService;
import com.breakuphelperai.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin(origins = "*")
public class AiCoachController {

    @Autowired
    private AiCoachService aiCoachService;

    @Autowired
    private AuthService authService;

    @PostMapping("/user/{userId}/urge-shield")
    public ResponseEntity<?> urgeShield(
            @PathVariable Long userId,
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody Map<String, String> payload) {
        try {
            authService.validateUserToken(token, userId);
            String reason = payload.getOrDefault("urgeReason", "Missing them late at night");
            return ResponseEntity.ok(aiCoachService.triggerUrgeShield(userId, reason));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/user/{userId}/coach")
    public ResponseEntity<?> dailyCoach(
            @PathVariable Long userId,
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody Map<String, Object> payload) {
        try {
            authService.validateUserToken(token, userId);
            int mood = Integer.parseInt(payload.getOrDefault("moodScore", 3).toString());
            String message = payload.getOrDefault("message", "Feeling low today").toString();
            return ResponseEntity.ok(aiCoachService.getCoachingAdvice(userId, mood, message));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/user/{userId}/story-coach")
    public ResponseEntity<?> storyCoach(
            @PathVariable Long userId,
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody Map<String, String> payload) {
        try {
            authService.validateUserToken(token, userId);
            String fullStory = payload.getOrDefault("story", "");
            if (fullStory.isBlank()) {
                return ResponseEntity.badRequest().body(Map.of("error", "Please share your story first."));
            }
            String biggestQuestion = payload.getOrDefault("question", "Why did this happen and what should I do next?");
            return ResponseEntity.ok(aiCoachService.analyzeBreakupStory(userId, fullStory, biggestQuestion));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }
}