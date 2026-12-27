package me.roton.zerotick.user;

import jakarta.servlet.http.Cookie;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminUserApiIT extends ApiIT {

    @Test
    void firstAdminIsCreatedOnStartup() throws Exception {
        mockMvc.perform(as(adminToken(), get("/api/me")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(ADMIN_EMAIL))
            .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    @Test
    void newRoleWorksAfterRefresh() throws Exception {
        String email = uniqueEmail();
        Cookie cookie = register(email).getCookie("refresh_token");

        changeRole(adminToken(), userId(email), "SELLER")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.role").value("SELLER"));

        MockHttpServletResponse refreshed = mockMvc.perform(post("/api/auth/refresh").cookie(cookie))
            .andReturn().getResponse();
        mockMvc.perform(as(accessToken(refreshed), get("/api/seller/anything")))
            .andExpect(status().isNotFound());
    }

    @Test
    void buyerCannotChangeRoles() throws Exception {
        String email = uniqueEmail();
        String token = accessToken(register(email));

        changeRole(token, userId(email), "ADMIN")
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void unknownUserIsNotFound() throws Exception {
        changeRole(adminToken(), 999_999_999, "SELLER")
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void missingOrUnknownRoleIsBadRequest() throws Exception {
        String email = uniqueEmail();
        register(email);
        String admin = adminToken();

        changeRole(admin, userId(email), "KING").andExpect(status().isBadRequest());
        mockMvc.perform(as(admin, json(patch("/api/admin/users/{id}/role", userId(email)), "{}")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void formerAdminCannotReturnTheRole() throws Exception {
        String email = uniqueEmail();
        String formerAdmin = tokenOfNewAdmin(email);
        changeRole(adminToken(), userId(email), "BUYER").andExpect(status().isOk());

        changeRole(formerAdmin, userId(email), "ADMIN")
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mockMvc.perform(as(formerAdmin, json(post("/api/admin/users/{id}/deposit", userId(email)), """
            {"amount": 5000}
            """))).andExpect(status().isForbidden());

        mockMvc.perform(as(formerAdmin, get("/api/me"))).andExpect(jsonPath("$.role").value("BUYER"));
    }

    @Test
    void blockedAdminLosesAccessAtOnce() throws Exception {
        String email = uniqueEmail();
        String blockedAdmin = tokenOfNewAdmin(email);
        jdbc.update("update users set blocked = true where email = ?", email);

        changeRole(blockedAdmin, userId(email), "ADMIN").andExpect(status().isForbidden());
    }

    @Test
    void guestCannotReachAdminApi() throws Exception {
        mockMvc.perform(json(patch("/api/admin/users/{id}/role", 1), """
                {"role": "ADMIN"}
                """))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    private String tokenOfNewAdmin(String email) throws Exception {
        register(email);
        changeRole(adminToken(), userId(email), "ADMIN").andExpect(status().isOk());
        String token = accessToken(login(email, PASSWORD).andReturn().getResponse());
        changeRole(token, userId(email), "ADMIN").andExpect(status().isOk());
        return token;
    }

    private ResultActions changeRole(String token, long userId, String role) throws Exception {
        return mockMvc.perform(as(token, json(patch("/api/admin/users/{id}/role", userId), """
            {"role": "%s"}
            """.formatted(role))));
    }
}
