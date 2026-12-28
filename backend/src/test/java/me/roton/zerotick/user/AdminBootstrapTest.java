package me.roton.zerotick.user;

import me.roton.zerotick.user.admin.AdminBootstrap;
import me.roton.zerotick.user.admin.AdminProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AdminBootstrapTest {
    private static final String EMAIL = "admin@zerotick.test";

    private final UserRepository users = mock(UserRepository.class);
    private final UserService userService = mock(UserService.class);

    @Test
    void adminIsCreatedOnce() throws Exception {
        run(EMAIL, "admin-test-password");
        verify(userService).create(EMAIL, "admin-test-password", "Admin", Role.ADMIN);

        when(users.existsByEmail(EMAIL)).thenReturn(true);
        run(EMAIL, "admin-test-password");
        verifyNoMoreInteractions(userService);
    }

    @ParameterizedTest
    @CsvSource(value = {"admin@zerotick.test,''", "admin@zerotick.test,NULL", "'',admin-test-password"}, nullValues = "NULL")
    void adminNeedsEmailAndPassword(String email, String password) throws Exception {
        run(email, password);

        verify(userService, never()).create(any(), any(), any(), any());
    }

    private void run(String email, String password) throws Exception {
        new AdminBootstrap(new AdminProperties(email, password), users, userService).run(null);
    }
}
