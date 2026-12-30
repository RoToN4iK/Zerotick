package me.roton.zerotick.auth;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
class AuthApiIT {

    private static final String PASSWORD = "correct-horse-1";

    @Autowired
    MockMvc mockMvc;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void registeredUserIsBuyerAndCanReadOwnProfile() throws Exception {
        String email = uniqueEmail();

        String body = register(email, PASSWORD, "Ivan")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        me(token)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.email").value(email))
            .andExpect(jsonPath("$.displayName").value("Ivan"))
            .andExpect(jsonPath("$.role").value("BUYER"))
            .andExpect(content().string(not(containsString("assword"))));
    }

    @Test
    void loginReturnsWorkingToken() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Ivan").andExpect(status().isCreated());

        String body = login(email, PASSWORD)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.expiresIn").value(900))
            .andReturn().getResponse().getContentAsString();

        me(JsonPath.read(body, "$.accessToken"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void emailIsCaseInsensitive() throws Exception {
        String email = uniqueEmail();
        register(email.toUpperCase(), PASSWORD, "Ivan").andExpect(status().isCreated());

        login(email, PASSWORD).andExpect(status().isOk());
        register(email, PASSWORD, "Ivan")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Ivan").andExpect(status().isCreated());

        String wrongPassword = login(email, "wrong-password")
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
            .andReturn().getResponse().getContentAsString();
        String unknownEmail = login(uniqueEmail(), PASSWORD)
            .andExpect(status().isUnauthorized())
            .andReturn().getResponse().getContentAsString();

        assertThat(unknownEmail).isEqualTo(wrongPassword);
    }

    @Test
    void blockedUserCannotLogIn() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Ivan").andExpect(status().isCreated());
        jdbc.update("update users set blocked = true where email = ?", email);

        login(email, PASSWORD)
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCOUNT_BLOCKED"));
    }

    @Test
    void invalidFieldsAreListedInErrors() throws Exception {
        register("not-an-email", "short-7", "I")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors.email").exists())
            .andExpect(jsonPath("$.errors.password").exists())
            .andExpect(jsonPath("$.errors.displayName").exists());
    }

    @Test
    void passwordOver72BytesIsRejected() throws Exception {
        register(uniqueEmail(), "ї".repeat(40), "Ivan")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        register(uniqueEmail(), "ї".repeat(36), "Ivan")
            .andExpect(status().isCreated());
    }

    @Test
    void passwordIsStoredHashed() throws Exception {
        String email = uniqueEmail();
        register(email, PASSWORD, "Ivan").andExpect(status().isCreated());

        String hash = jdbc.queryForObject("select password_hash from users where email = ?", String.class, email);
        assertThat(hash).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void missingOrBrokenTokenIsUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/me"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        me("not.a.token")
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void buyerCannotReachAdminApi() throws Exception {
        String body = register(uniqueEmail(), PASSWORD, "Ivan")
            .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        mockMvc.perform(get("/api/admin/anything").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void metaStaysPublic() throws Exception {
        mockMvc.perform(get("/api/meta")).andExpect(status().isOk());
    }

    @Test
    void nameIsWrittenInLatinLetters() throws Exception {
        for (String name : List.of("Іван", "Ivаn", "Юля K", "山田", "Ivan 😀")) {
            register(uniqueEmail(), PASSWORD, name)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.displayName").exists());
        }
        for (String name : List.of("Štefan Kováč", "Anne-Marie O'Neil", "Jan ml.", "RoToN4iK")) {
            register(uniqueEmail(), PASSWORD, name).andExpect(status().isCreated());
        }
    }

    private ResultActions register(String email, String password, String displayName) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"email": "%s", "password": "%s", "displayName": "%s"}
                """.formatted(email, password, displayName)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"email": "%s", "password": "%s"}
                """.formatted(email, password)));
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(get("/api/me").header("Authorization", "Bearer " + token));
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@zerotick.test";
    }
}
