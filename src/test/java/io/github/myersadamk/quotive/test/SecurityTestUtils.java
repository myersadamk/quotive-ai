package io.github.myersadamk.quotive.test;

import java.util.function.Supplier;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Test utilities for setting up security context in tests.
 *
 * <p>Usage:
 * <pre>
 * var result = SecurityTestUtils.asUser("alice", "user", () -> {
 *     return myService.doSomething();
 * });
 * </pre>
 */
public final class SecurityTestUtils {

    private SecurityTestUtils() {}

    /**
     * Execute a block as a specific user with the given role.
     *
     * @param userId the user ID to set in the authentication
     * @param role the role (user, admin, etc.)
     * @param action the action to execute
     * @return the result of the action
     */
    public static <T> T asUser(String userId, String role, Supplier<T> action) {
        var auth = new TestingAuthenticationToken(
                userId, null, "ROLE_" + role.toUpperCase(), "SCOPE_read:quotes", "SCOPE_write:preferences");
        auth.setAuthenticated(true);

        var previous = SecurityContextHolder.getContext().getAuthentication();
        try {
            SecurityContextHolder.getContext().setAuthentication(auth);
            return action.get();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(previous);
        }
    }

    /**
     * Execute a block as an admin user.
     *
     * @param userId the user ID to set in the authentication
     * @param action the action to execute
     * @return the result of the action
     */
    public static <T> T asAdmin(String userId, Supplier<T> action) {
        var auth = new TestingAuthenticationToken(
                userId, null, "ROLE_ADMIN", "SCOPE_read:quotes", "SCOPE_write:preferences", "SCOPE_admin:quotes");
        auth.setAuthenticated(true);

        var previous = SecurityContextHolder.getContext().getAuthentication();
        try {
            SecurityContextHolder.getContext().setAuthentication(auth);
            return action.get();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(previous);
        }
    }

    /**
     * Execute a block as an anonymous user (no authentication).
     *
     * @param action the action to execute
     * @return the result of the action
     */
    public static <T> T asAnonymous(Supplier<T> action) {
        var previous = SecurityContextHolder.getContext().getAuthentication();
        try {
            SecurityContextHolder.clearContext();
            return action.get();
        } finally {
            SecurityContextHolder.getContext().setAuthentication(previous);
        }
    }
}
