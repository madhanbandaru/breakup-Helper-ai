package com.breakuphelperai.service;

import com.breakuphelperai.entity.AppUser;
import com.breakuphelperai.entity.HealingLog;
import com.breakuphelperai.repository.AppUserRepository;
import com.breakuphelperai.repository.HealingLogRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class HealingLogService {

    @Autowired
    private HealingLogRepository logRepository;

    @Autowired
    private AppUserRepository userRepository;

    // 1. Save Today's Log (Strictly ONCE per day — locked until tomorrow)
    public HealingLog saveDailyLog(Long userId, HealingLog incomingLog) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        LocalDate today = LocalDate.now();

        if (logRepository.findByUserIdAndLogDate(userId, today).isPresent()) {
            throw new RuntimeException("Today's check-in is already locked in! Come back tomorrow to log your next day.");
        }

        HealingLog logToSave = new HealingLog();
        logToSave.setUser(user);
        logToSave.setLogDate(today);
        logToSave.setMoodScore(incomingLog.getMoodScore());
        logToSave.setNoContactMaintained(incomingLog.isNoContactMaintained());
        logToSave.setJournalNote(incomingLog.getJournalNote());

        return logRepository.save(logToSave);
    }

    // 2. Get User's Logs
    public List<HealingLog> getUserLogs(Long userId) {
        return logRepository.findByUserIdOrderByLogDateDesc(userId);
    }

    // 3. Calculate True Consecutive Streak (Unique days from latest log until a break)
    public Map<String, Object> getUserStreakStats(Long userId) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        List<HealingLog> logs = logRepository.findByUserIdOrderByLogDateDesc(userId);

        long streak = 0;
        LocalDate lastCountedDate = null;

        for (HealingLog log : logs) {
            if (!log.isNoContactMaintained()) {
                break;
            }
            if (lastCountedDate == null || !log.getLogDate().equals(lastCountedDate)) {
                streak++;
                lastCountedDate = log.getLogDate();
            }
        }

        String badge;
        if (streak == 0) badge = "Day 0 - Ready to Begin";
        else if (streak < 7) badge = "First Steps Warrior";
        else if (streak < 21) badge = "1-Week Strong";
        else if (streak < 30) badge = "21-Day Habit Builder";
        else badge = "30+ Days Unstoppable";

        Map<String, Object> stats = new HashMap<>();
        stats.put("userId", userId);
        stats.put("userName", user.getName());
        stats.put("noContactDays", streak);
        stats.put("targetDays", user.getTargetNoContactDays());
        stats.put("milestoneBadge", badge);
        return stats;
    }
}