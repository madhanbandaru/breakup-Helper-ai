package com.breakuphelperai.service;

import com.breakuphelperai.entity.AppUser;
import com.breakuphelperai.repository.AppUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AuthService {

    @Autowired
    private AppUserRepository userRepository;

    @Autowired(required = false)
    private JavaMailSender mailSender;

    @Value("${app.auth.secret:BreakupHelperAI_DefaultSecretKey_2026}")
    private String authSecret;

    private static class OtpEntry {
        String otp;
        LocalDateTime expiresAt;

        OtpEntry(String otp, LocalDateTime expiresAt) {
            this.otp = otp;
            this.expiresAt = expiresAt;
        }
    }

    private final Map<String, OtpEntry> otpStore = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    // 1. Send 6-Digit OTP to Email
    public Map<String, Object> sendOtp(String email) {
        if (email == null || !email.contains("@")) {
            throw new RuntimeException("Valid email address is required");
        }

        String normalizedEmail = email.trim().toLowerCase();
        String otp = String.format("%06d", random.nextInt(1000000));
        otpStore.put(normalizedEmail, new OtpEntry(otp, LocalDateTime.now().plusMinutes(5)));

        System.out.println("=== OTP for " + normalizedEmail + " : " + otp + " (Valid 5 mins) ===");

        boolean emailSent = false;
        if (mailSender != null) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(normalizedEmail);
                message.setSubject("Your Breakup Helper AI OTP");
                message.setText("Your 6-digit verification code is: " + otp + "\n\nThis code expires in 5 minutes.");
                mailSender.send(message);
                emailSent = true;
            } catch (Exception e) {
                System.out.println("SMTP send failed: " + e.getMessage());
            }
        }

        Map<String, Object> response = new HashMap<>();
        response.put("message", emailSent ? "OTP sent to your email" : "OTP generated (check console)");
        response.put("email", normalizedEmail);
        response.put("isExistingUser", userRepository.existsByEmail(normalizedEmail));
        return response;
    }

    // 2. Register New User with OTP
    public Map<String, Object> register(String email, String otp, String name) {
        if (email == null || otp == null) {
            throw new RuntimeException("Email and OTP are required");
        }
        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new RuntimeException("Email already registered! Please use login.");
        }
        validateOtp(normalizedEmail, otp);

        AppUser newUser = new AppUser();
        newUser.setEmail(normalizedEmail);
        newUser.setName((name != null && !name.isBlank()) ? name.trim() : normalizedEmail.split("@")[0]);
        AppUser savedUser = userRepository.save(newUser);

        return createSessionResponse(savedUser, "Registration successful");
    }

    // 3. Login Existing User with OTP
    public Map<String, Object> login(String email, String otp) {
        if (email == null || otp == null) {
            throw new RuntimeException("Email and OTP are required");
        }
        String normalizedEmail = email.trim().toLowerCase();
        AppUser user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new RuntimeException("Account not found! Please register first."));
        validateOtp(normalizedEmail, otp);

        return createSessionResponse(user, "Login successful");
    }

    // 4. Logout User (Client clears localStorage)
    public Map<String, String> logout(String token) {
        return Map.of("message", "Logged out successfully");
    }

    // 5. Get User Profile + Mapped HealingLogs
    public AppUser getUserDetails(Long userId) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        user.setPassword(null);
        return user;
    }

    // 6. Validate Stateless HMAC-Signed Token (Survives server restarts!)
    public void validateUserToken(String token, Long userId) {
        if (token == null || token.isBlank()) {
            throw new RuntimeException("Missing Authorization token. Please login first.");
        }
        String cleanToken = token.replace("Bearer ", "").trim();
        String[] parts = cleanToken.split("\\.");
        if (parts.length != 3) {
            throw new RuntimeException("Invalid token format. Please login again.");
        }

        try {
            long tokenUserId = Long.parseLong(parts[0]);
            long expiresAtEpoch = Long.parseLong(parts[1]);
            String providedSignature = parts[2];

            String payload = tokenUserId + "." + expiresAtEpoch;
            String expectedSignature = signPayload(payload);

            // Constant-time signature verification
            if (!MessageDigest.isEqual(
                    expectedSignature.getBytes(StandardCharsets.UTF_8),
                    providedSignature.getBytes(StandardCharsets.UTF_8))) {
                throw new RuntimeException("Invalid token signature. Please login again.");
            }

            if (Instant.now().getEpochSecond() > expiresAtEpoch) {
                throw new RuntimeException("Session expired. Please login again.");
            }

            if (tokenUserId != userId) {
                throw new RuntimeException("Unauthorized access: Token does not match user.");
            }
        } catch (NumberFormatException e) {
            throw new RuntimeException("Corrupted session token. Please login again.");
        }
    }

    private void validateOtp(String normalizedEmail, String otp) {
        OtpEntry entry = otpStore.get(normalizedEmail);
        if (entry == null) {
            throw new RuntimeException("No OTP requested for this email");
        }
        if (LocalDateTime.now().isAfter(entry.expiresAt)) {
            otpStore.remove(normalizedEmail);
            throw new RuntimeException("OTP has expired. Please request a new one");
        }
        if (!entry.otp.equals(otp.trim())) {
            throw new RuntimeException("Invalid OTP");
        }
        otpStore.remove(normalizedEmail);
    }

    private Map<String, Object> createSessionResponse(AppUser user, String message) {
        long expiresAt = Instant.now().plus(7, ChronoUnit.DAYS).getEpochSecond();
        String payload = user.getId() + "." + expiresAt;
        String token = payload + "." + signPayload(payload);

        Map<String, Object> response = new HashMap<>();
        response.put("message", message);
        response.put("token", token);
        response.put("userId", user.getId());
        response.put("name", user.getName());
        response.put("email", user.getEmail());
        response.put("targetNoContactDays", user.getTargetNoContactDays());
        return response;
    }

    private String signPayload(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(authSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            mac.init(keySpec);
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawHmac);
        } catch (Exception e) {
            throw new RuntimeException("Token signing error: " + e.getMessage());
        }
    }
}