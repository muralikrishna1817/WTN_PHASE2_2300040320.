package com.library.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.auth.dto.CreateLibrarianRequest;
import com.library.auth.dto.LoginRequest;
import com.library.auth.dto.RegisterRequest;
import com.library.auth.dto.UpdateProfileRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${internal.service-token}")
    private String internalServiceToken;

    @Test
    void registerLoginAndUpdateOwnProfile() throws Exception {
        RegisterRequest register = new RegisterRequest("Test Member", "testmember@library.com", "Secret@123");
        MvcResult regResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(register)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.role").value("MEMBER"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        JsonNode regJson = objectMapper.readTree(regResult.getResponse().getContentAsString());
        String token = regJson.get("token").asText();

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("testmember@library.com"));

        mockMvc.perform(put("/api/users/me")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProfileRequest("Updated Name", null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Updated Name"));
    }

    @Test
    void memberCannotListMembersOrManageLibrarians() throws Exception {
        String memberToken = loginAndGetToken("alice@library.com", "Member@123");

        mockMvc.perform(get("/api/members")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/librarians")
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void librarianCanListMembersButCannotManageLibrarians() throws Exception {
        String librarianToken = loginAndGetToken("librarian@library.com", "Librarian@123");

        mockMvc.perform(get("/api/members")
                        .header("Authorization", "Bearer " + librarianToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").isNumber());

        mockMvc.perform(post("/api/librarians")
                        .header("Authorization", "Bearer " + librarianToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateLibrarianRequest("Another Lib", "anotherlib@library.com", "Secret@123"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreateAndListLibrarians() throws Exception {
        String adminToken = loginAndGetToken("admin@library.com", "Admin@123");

        mockMvc.perform(post("/api/librarians")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CreateLibrarianRequest("Second Lib", "secondlib@library.com", "Secret@123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("LIBRARIAN"));

        mockMvc.perform(get("/api/librarians")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void internalEndpointRequiresServiceToken() throws Exception {
        mockMvc.perform(get("/internal/users/1/status"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/users/1/status")
                        .header("X-Service-Token", "wrong-token"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/internal/users/1/status")
                        .header("X-Service-Token", internalServiceToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    private String loginAndGetToken(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest(email, password))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
