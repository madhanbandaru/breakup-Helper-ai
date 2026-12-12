package com.breakuphelperai.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Service
public class EmailService {

    @Value("${resend.api.key:}")
    private String resendApiKey;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    public void sendOtpEmail(String toEmail, String otp) {
        if (resendApiKey == null || resendApiKey.isBlank()) {
            System.out.println("RESEND_API_KEY missing. OTP for " + toEmail + " is: " + otp);
            return;
        }

        try {
            String jsonBody = """
                {
                  "from": "Breakup Helper AI <onboarding@resend.dev>",
                  "to": ["%s"],
                  "subject": "Your Breakup Helper AI Login OTP: %s",
                  "html": "<div style='font-family:sans-serif;padding:20px;background:#09090b;color:#6ee7b7;border-radius:12px;'><h2>💚 Breakup Helper AI</h2><p>Your 6-digit verification OTP is:</p><h1 style='letter-spacing:6px;color:#34d399;'>%s</h1><p style='font-size:12px;color:#a7f3d0;'>Valid for 5 minutes.</p></div>"
                }
                """.formatted(toEmail, otp, otp);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.resend.com/emails"))
                    .header("Authorization", "Bearer " + resendApiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                System.err.println("Resend API error: " + response.body());
            }
        } catch (Exception e) {
            System.err.println("Failed to send OTP email: " + e.getMessage());
        }
    }
}