package io.github.myersadamk.quotive.api.filter.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.filter.ratelimit.RateLimitService.RateLimitResult;
import jakarta.servlet.FilterChain;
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
@DisplayName("RateLimitFilter")
class RateLimitFilterTest {

    @Mock
    RateLimitService rateLimitService;

    @Mock
    FilterChain filterChain;

    RateLimitFilter filter;
    MockHttpServletRequest request;
    MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        filter = new RateLimitFilter(rateLimitService);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Nested
    @DisplayName("tier resolution")
    class TierResolution {

        @Test
        @DisplayName("should use ANONYMOUS tier for unauthenticated requests")
        void shouldUseAnonymousTierForUnauthenticated() throws Exception {
            // Given
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.allowed(19));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verify(rateLimitService).tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false);
        }

        @Test
        @DisplayName("should use USER tier for authenticated users")
        void shouldUseUserTierForAuthenticated() throws Exception {
            // Given
            var auth = new TestingAuthenticationToken("alice", null, "ROLE_USER");
            SecurityContextHolder.getContext().setAuthentication(auth);
            when(rateLimitService.tryConsume("alice", RateLimitTier.USER, false))
                    .thenReturn(RateLimitResult.allowed(99));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verify(rateLimitService).tryConsume("alice", RateLimitTier.USER, false);
        }

        @Test
        @DisplayName("should use ADMIN tier for admin users")
        void shouldUseAdminTierForAdmins() throws Exception {
            // Given
            var auth = new TestingAuthenticationToken("admin", null, "ROLE_ADMIN");
            SecurityContextHolder.getContext().setAuthentication(auth);
            when(rateLimitService.tryConsume("admin", RateLimitTier.ADMIN, false))
                    .thenReturn(RateLimitResult.allowed(Long.MAX_VALUE));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verify(rateLimitService).tryConsume("admin", RateLimitTier.ADMIN, false);
        }
    }

    @Nested
    @DisplayName("when request is allowed")
    class WhenAllowed {

        @Test
        @DisplayName("should continue filter chain")
        void shouldContinueFilterChain() throws Exception {
            // Given
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.allowed(19));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verify(filterChain).doFilter(request, response);
        }

        @Test
        @DisplayName("should set rate limit headers")
        void shouldSetRateLimitHeaders() throws Exception {
            // Given
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.allowed(15));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            assertThat(response.getHeader("X-RateLimit-Limit")).isEqualTo("20");
            assertThat(response.getHeader("X-RateLimit-Remaining")).isEqualTo("15");
        }
    }

    @Nested
    @DisplayName("when request is rejected")
    class WhenRejected {

        @Test
        @DisplayName("should return 429 status")
        void shouldReturn429Status() throws Exception {
            // Given
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.rejected(0, 45));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            assertThat(response.getStatus()).isEqualTo(429);
        }

        @Test
        @DisplayName("should not continue filter chain")
        void shouldNotContinueFilterChain() throws Exception {
            // Given
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.rejected(0, 45));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verifyNoInteractions(filterChain);
        }

        @Test
        @DisplayName("should set Retry-After header")
        void shouldSetRetryAfterHeader() throws Exception {
            // Given
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.rejected(0, 45));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            assertThat(response.getHeader("Retry-After")).isEqualTo("45");
        }

        @Test
        @DisplayName("should return JSON error body")
        void shouldReturnJsonErrorBody() throws Exception {
            // Given
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.rejected(0, 45));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            assertThat(response.getContentType()).isEqualTo("application/json");
            assertThat(response.getContentAsString()).contains("rate_limit_exceeded");
            assertThat(response.getContentAsString()).contains("45");
        }
    }

    @Nested
    @DisplayName("key resolution")
    class KeyResolution {

        @Test
        @DisplayName("should use getRemoteAddr for anonymous requests")
        void shouldUseRemoteAddrForAnonymous() throws Exception {
            // Given - MockHttpServletRequest defaults to 127.0.0.1
            // In production with forward-headers-strategy=native, getRemoteAddr()
            // returns the real client IP from trusted X-Forwarded-For headers
            when(rateLimitService.tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false))
                    .thenReturn(RateLimitResult.allowed(19));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verify(rateLimitService).tryConsume("127.0.0.1", RateLimitTier.ANONYMOUS, false);
        }

        @Test
        @DisplayName("should use principal name for authenticated users")
        void shouldUsePrincipalNameForAuthenticated() throws Exception {
            // Given
            var auth = new TestingAuthenticationToken("auth0|abc123", null, "ROLE_USER");
            SecurityContextHolder.getContext().setAuthentication(auth);
            when(rateLimitService.tryConsume("auth0|abc123", RateLimitTier.USER, false))
                    .thenReturn(RateLimitResult.allowed(99));

            // When
            filter.doFilterInternal(request, response, filterChain);

            // Then
            verify(rateLimitService).tryConsume("auth0|abc123", RateLimitTier.USER, false);
        }
    }
}
