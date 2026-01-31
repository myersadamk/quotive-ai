package io.github.myersadamk.quotive.api.filter.auth;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import jakarta.servlet.FilterChain;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@ExtendWith(MockitoExtension.class)
@DisplayName("UserResolutionFilter")
class UserResolutionFilterTest {

    @Mock
    UserResolutionService userResolutionService;

    @Mock
    CurrentUserProvider currentUserProvider;

    @Mock
    FilterChain filterChain;

    UserResolutionFilter filter;
    MockHttpServletRequest request;
    MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        filter = new UserResolutionFilter(userResolutionService, currentUserProvider);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("when authenticated")
    class WhenAuthenticated {

        @Test
        @DisplayName("should resolve user and set in provider")
        void shouldResolveUserAndSetInProvider() throws Exception {
            // Given
            var auth = new TestingAuthenticationToken("auth0|test123", null, "ROLE_USER");
            SecurityContextHolder.getContext().setAuthentication(auth);

            var resolvedUser = createTestUser("auth0|test123");
            when(userResolutionService.resolveUser("auth0|test123")).thenReturn(resolvedUser);

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verify(currentUserProvider).setCurrentUser(resolvedUser);
            verify(currentUserProvider).clear();
            verify(filterChain).doFilter(request, response);
        }
    }

    @Nested
    @DisplayName("when not authenticated")
    class WhenNotAuthenticated {

        @Test
        @DisplayName("should not resolve user")
        void shouldNotResolveUser() throws Exception {
            // Given - no authentication set

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verifyNoInteractions(userResolutionService);
            verify(filterChain).doFilter(request, response);
        }
    }

    @Nested
    @DisplayName("when anonymous user")
    class WhenAnonymousUser {

        @Test
        @DisplayName("should not resolve user for anonymous authentication")
        void shouldNotResolveUserForAnonymousAuthentication() throws Exception {
            // Given
            var auth = new TestingAuthenticationToken("anonymousUser", null);
            auth.setAuthenticated(true);
            SecurityContextHolder.getContext().setAuthentication(auth);

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verifyNoInteractions(userResolutionService);
            verify(filterChain).doFilter(request, response);
        }
    }

    Entity<UUID, UserProfile> createTestUser(String externalRef) {
        var profile =
                UserProfile.builder().externalRef(externalRef).langPref("en").build();
        var metadata = new EntityMetadata(Instant.now(), Instant.now(), true);
        return new Entity<>(UUID.randomUUID(), profile, metadata);
    }
}
