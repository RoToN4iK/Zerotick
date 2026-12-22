package me.roton.zerotick.user;

import jakarta.servlet.http.Cookie;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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

    private ResultActions changeRole(String token, long userId, String role) throws Exception {
        return mockMvc.perform(as(token, json(patch("/api/admin/users/{id}/role", userId), """
            {"role": "%s"}
            """.formatted(role))));
    }
}
