package me.roton.zerotick.auth;

import jakarta.servlet.http.Cookie;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SessionApiIT extends ApiIT {

    @Test
    void registerAndLoginSetProtectedCookie() throws Exception {
        String email = uniqueEmail();

        assertProtected(register(email));
        assertProtected(login(email, PASSWORD).andReturn().getResponse());
    }

    @Test
    void refreshReturnsNewWorkingToken() throws Exception {
        String email = uniqueEmail();
        Cookie cookie = refreshCookie(register(email));

        MockHttpServletResponse response = refresh(cookie)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andReturn().getResponse();

        mockMvc.perform(as(accessToken(response), get("/api/me")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void sameCookieWorksTwice() throws Exception {
        Cookie cookie = refreshCookie(register(uniqueEmail()));

        refresh(cookie).andExpect(status().isOk());
        refresh(cookie).andExpect(status().isOk());
    }

    @Test
    void missingOrUnknownCookieIsRejected() throws Exception {
        assertInvalid(mockMvc.perform(post("/api/auth/refresh")));
        assertInvalid(refresh(new Cookie("refresh_token", "made-up")));
    }

    @Test
    void expiredSessionIsRejected() throws Exception {
        String email = uniqueEmail();
        Cookie cookie = refreshCookie(register(email));
        jdbc.update("update refresh_tokens set expires_at = now() - interval '1 second' where user_id = ?", userId(email));

        assertInvalid(refresh(cookie));
    }

    @Test
    void blockedUserCannotRefresh() throws Exception {
        String email = uniqueEmail();
        Cookie cookie = refreshCookie(register(email));
        jdbc.update("update users set blocked = true where email = ?", email);

        refresh(cookie)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"));
    }

    @Test
    void logoutEndsOnlyThisSession() throws Exception {
        String email = uniqueEmail();
        Cookie laptop = refreshCookie(register(email));
        Cookie phone = refreshCookie(login(email, PASSWORD).andReturn().getResponse());

        MockHttpServletResponse response = mockMvc.perform(post("/api/auth/logout").cookie(laptop))
            .andExpect(status().isNoContent())
            .andReturn().getResponse();

        assertThat(response.getCookie("refresh_token")).isNotNull();
        assertThat(response.getCookie("refresh_token").getMaxAge()).isZero();
        assertThat(response.getCookie("refresh_token").getPath()).isEqualTo("/api/auth");
        assertInvalid(refresh(laptop));
        refresh(phone).andExpect(status().isOk());
    }

    @Test
    void logoutWithoutCookieIsFine() throws Exception {
        mockMvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void onlyTokenHashIsStored() throws Exception {
        String email = uniqueEmail();
        String token = refreshCookie(register(email)).getValue();

        String stored = jdbc.queryForObject(
            "select token_hash from refresh_tokens where user_id = ?", String.class, userId(email));
        assertThat(stored).hasSize(64).isNotEqualTo(token);
    }

    @Test
    void loginRemovesExpiredSessionsOfThisUser() throws Exception {
        String email = uniqueEmail();
        register(email);
        jdbc.update("update refresh_tokens set expires_at = now() - interval '1 second' where user_id = ?", userId(email));

        login(email, PASSWORD).andExpect(status().isOk());

        Integer sessions = jdbc.queryForObject(
            "select count(*) from refresh_tokens where user_id = ?", Integer.class, userId(email));
        assertThat(sessions).isEqualTo(1);
    }

    private ResultActions refresh(Cookie cookie) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").cookie(cookie));
    }

    private static void assertInvalid(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    private static void assertProtected(MockHttpServletResponse response) {
        Cookie cookie = refreshCookie(response);
        assertThat(cookie.getValue()).hasSizeGreaterThanOrEqualTo(43);
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSecure()).isTrue();
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.getMaxAge()).isEqualTo(7 * 24 * 60 * 60);
        assertThat(response.getHeader("Set-Cookie")).contains("SameSite=Strict");
    }

    private static Cookie refreshCookie(MockHttpServletResponse response) {
        Cookie cookie = response.getCookie("refresh_token");
        assertThat(cookie).as("cookie refresh_token").isNotNull();
        return cookie;
    }
}
