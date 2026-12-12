package com.breakuphelperai.controller;

import com.breakuphelperai.entity.HealingLog;
import com.breakuphelperai.service.AuthService;
import com.breakuphelperai.service.HealingLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/logs")
@CrossOrigin(origins = "*")
public class HealingLogController {

    @Autowired
    private HealingLogService service;

    @Autowired
    private AuthService authService;

    @PostMapping("/user/{userId}")
    public ResponseEntity<?> saveLog(
            @PathVariable Long userId,
            @RequestHeader(value = "Authorization", required = false) String token,
            @RequestBody HealingLog log) {
        try {
            authService.validateUserToken(token, userId);
            return ResponseEntity.ok(service.saveDailyLog(userId, log));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<?> getUserLogs(
            @PathVariable Long userId,
            @RequestHeader(value = "Authorization", required = false) String token) {
        try {
            authService.validateUserToken(token, userId);
            return ResponseEntity.ok(service.getUserLogs(userId));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/user/{userId}/streak")
    public ResponseEntity<?> getUserStreak(
            @PathVariable Long userId,
            @RequestHeader(value = "Authorization", required = false) String token) {
        try {
            authService.validateUserToken(token, userId);
            return ResponseEntity.ok(service.getUserStreakStats(userId));
        } catch (RuntimeException e) {
            return ResponseEntity.status(401).body(Map.of("error", e.getMessage()));
        }
    }
}