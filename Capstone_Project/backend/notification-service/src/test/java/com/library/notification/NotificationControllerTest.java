package com.library.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.notification.dto.CreateNotificationRequest;
import com.library.notification.repository.NotificationRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private NotificationRepository notificationRepository;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${internal.service-token}")
    private String internalServiceToken;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
    }

    @Test
    void memberCanReadAndMarkOwnNotificationsButNotOthers() throws Exception {
        String member3Token = createToken(3L, "alice@library.com", "MEMBER");
        String member4Token = createToken(4L, "bob@library.com", "MEMBER");

        String json = mockMvc.perform(post("/internal/notifications")
                        .header("X-Service-Token", internalServiceToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateNotificationRequest(3L, "LOAN_ISSUED", "Issued Clean Code", "evt-1"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Long notifId = objectMapper.readTree(json).get("id").asLong();

        mockMvc.perform(get("/api/notifications/my")
                        .header("Authorization", "Bearer " + member3Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(patch("/api/notifications/" + notifId + "/read")
                        .header("Authorization", "Bearer " + member4Token))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/notifications/" + notifId + "/read")
                        .header("Authorization", "Bearer " + member3Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.read").value(true));
    }

    private String createToken(Long userId, String email, String role) {
        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(Date.from(Instant.now().plusSeconds(3600)))
                .signWith(key)
                .compact();
    }
}
