package me.roton.zerotick.wallet;

import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class WalletApiIT extends ApiIT {

    @Test
    void newUserGetsSignupDeposit() throws Exception {
        String email = uniqueEmail();
        String token = accessToken(register(email));

        wallet(token)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deposit").value(2000.0))
            .andExpect(jsonPath("$.buyingPower").value(20000.0))
            .andExpect(jsonPath("$.reserved").value(0.0))
            .andExpect(jsonPath("$.available").value(20000.0))
            .andExpect(jsonPath("$.selfDepositRemaining").value(10000.0))
            .andExpect(jsonPath("$.recentEntries.length()").value(1))
            .andExpect(jsonPath("$.recentEntries[0].type").value("DEPOSIT"))
            .andExpect(jsonPath("$.recentEntries[0].depositSource").value("SIGNUP"))
            .andExpect(jsonPath("$.recentEntries[0].amount").value(2000.0));
        assertLedgerMatchesDeposit(email);
    }

    @Test
    void reservedMoneyIsNotAvailable() throws Exception {
        String email = uniqueEmail();
        String token = accessToken(register(email));
        jdbc.update("update wallets set reserved = 1500.50 where user_id = ?", userId(email));

        wallet(token)
            .andExpect(jsonPath("$.reserved").value(1500.5))
            .andExpect(jsonPath("$.buyingPower").value(20000.0))
            .andExpect(jsonPath("$.available").value(18499.5));
    }

    @Test
    void walletRequiresLogin() throws Exception {
        mockMvc.perform(get("/api/me/wallet"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void buyerDepositsUpToLimit() throws Exception {
        String email = uniqueEmail();
        String token = accessToken(register(email));

        selfDeposit(token, "5000")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deposit").value(7000.0))
            .andExpect(jsonPath("$.selfDepositRemaining").value(5000.0))
            .andExpect(jsonPath("$.recentEntries[0].depositSource").value("SELF"));
        selfDeposit(token, "5000.00")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deposit").value(12000.0))
            .andExpect(jsonPath("$.selfDepositRemaining").value(0.0));

        selfDeposit(token, "500")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("SELF_DEPOSIT_LIMIT_REACHED"));
        wallet(token)
            .andExpect(jsonPath("$.deposit").value(12000.0))
            .andExpect(jsonPath("$.recentEntries.length()").value(3));
        assertLedgerMatchesDeposit(email);
    }

    @Test
    void onlyFixedStepsAreAllowed() throws Exception {
        String token = accessToken(register(uniqueEmail()));

        selfDeposit(token, "700")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_DEPOSIT_AMOUNT"));
        selfDeposit(token, "-500")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        selfDeposit(token, "null")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        wallet(token).andExpect(jsonPath("$.deposit").value(2000.0));
    }

    @Test
    void sellerSeesWalletButCannotDeposit() throws Exception {
        String email = uniqueEmail();
        register(email);
        mockMvc.perform(as(adminToken(), json(patch("/api/admin/users/{id}/role", userId(email)), """
            {"role": "SELLER"}
            """)));
        String token = accessToken(login(email, PASSWORD).andReturn().getResponse());

        wallet(token).andExpect(status().isOk());
        selfDeposit(token, "500")
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminDepositDoesNotUseSelfLimit() throws Exception {
        String email = uniqueEmail();
        String token = accessToken(register(email));

        adminDeposit(adminToken(), userId(email), "50000.25")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deposit").value(52000.25))
            .andExpect(jsonPath("$.selfDepositRemaining").value(10000.0))
            .andExpect(jsonPath("$.recentEntries[0].depositSource").value("ADMIN"));
        wallet(token).andExpect(jsonPath("$.buyingPower").value(520002.5));
        assertLedgerMatchesDeposit(email);
    }

    @Test
    void adminDepositValidatesInput() throws Exception {
        String email = uniqueEmail();
        String token = accessToken(register(email));
        long id = userId(email);
        String admin = adminToken();

        for (String amount : new String[]{"0", "-1", "10.001", "null"}) {
            adminDeposit(admin, id, amount)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        adminDeposit(admin, 999_999_999, "100")
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
        adminDeposit(token, id, "100").andExpect(status().isForbidden());
        wallet(token).andExpect(jsonPath("$.deposit").value(2000.0));
    }

    @Test
    void onlyTwentyLatestEntriesAreReturned() throws Exception {
        String email = uniqueEmail();
        String token = accessToken(register(email));
        String admin = adminToken();
        for (int i = 1; i <= 21; i++) {
            adminDeposit(admin, userId(email), String.valueOf(i));
        }

        wallet(token)
            .andExpect(jsonPath("$.recentEntries.length()").value(20))
            .andExpect(jsonPath("$.recentEntries[0].amount").value(21.0))
            .andExpect(jsonPath("$.recentEntries[19].amount").value(2.0));
        assertLedgerMatchesDeposit(email);
    }

    private ResultActions wallet(String token) throws Exception {
        return mockMvc.perform(as(token, get("/api/me/wallet")));
    }

    private ResultActions selfDeposit(String token, String amount) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/me/wallet/deposit"), """
            {"amount": %s}
            """.formatted(amount))));
    }

    private ResultActions adminDeposit(String token, long userId, String amount) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/admin/users/{id}/deposit", userId), """
            {"amount": %s}
            """.formatted(amount))));
    }

    private void assertLedgerMatchesDeposit(String email) {
        BigDecimal deposit = jdbc.queryForObject(
            "select deposit from wallets where user_id = ?", BigDecimal.class, userId(email));
        BigDecimal ledger = jdbc.queryForObject(
            "select sum(amount) from wallet_ledger where type = 'DEPOSIT' and user_id = ?", BigDecimal.class, userId(email));
        assertThat(ledger).isEqualByComparingTo(deposit);
    }
}
