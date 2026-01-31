package io.github.myersadamk.quotive.test;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

@DisplayName("SecurityTestUtils")
class SecurityTestUtilsTest {

    @Test
    @DisplayName("asUser should set authentication context during execution")
    void asUserShouldSetAuthContext() {
        var result = SecurityTestUtils.asUser("test-user", "user", () -> {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            assertThat(auth).isNotNull();
            assertThat(auth.getName()).isEqualTo("test-user");
            assertThat(auth.getAuthorities()).anyMatch(a -> a.getAuthority().equals("ROLE_USER"));
            return "executed";
        });

        assertThat(result).isEqualTo("executed");
        // Context should be cleared after
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("asAdmin should set admin authentication context")
    void asAdminShouldSetAdminAuthContext() {
        SecurityTestUtils.asAdmin("admin-user", () -> {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            assertThat(auth.getAuthorities()).anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
            assertThat(auth.getAuthorities()).anyMatch(a -> a.getAuthority().equals("SCOPE_admin:quotes"));
            return null;
        });
    }

    @Test
    @DisplayName("asAnonymous should clear authentication context")
    void asAnonymousShouldClearAuthContext() {
        // Set up some auth first
        SecurityTestUtils.asUser("user", "user", () -> {
            // Now run as anonymous inside
            SecurityTestUtils.asAnonymous(() -> {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                assertThat(auth).isNull();
                return null;
            });
            return null;
        });
    }
}
