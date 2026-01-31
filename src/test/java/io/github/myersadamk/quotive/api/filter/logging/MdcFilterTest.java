package io.github.myersadamk.quotive.api.filter.logging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@DisplayName("MdcFilter")
class MdcFilterTest {

    MdcFilter filter;
    MockHttpServletRequest request;
    MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        filter = new MdcFilter();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        MDC.clear();
    }

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Nested
    @DisplayName("requestId")
    class RequestId {

        @Test
        @DisplayName("should use X-Request-ID header when provided")
        void shouldUseHeaderWhenProvided() throws Exception {
            // Given
            request.addHeader("X-Request-ID", "custom-trace-123");
            var capturedRequestId = new AtomicReference<String>();

            FilterChain chain = (req, res) -> capturedRequestId.set(MDC.get(MdcFilter.REQUEST_ID));

            // When
            filter.doFilterInternal(request, response, chain);

            // Then
            assertThat(capturedRequestId.get()).isEqualTo("custom-trace-123");
        }

        @Test
        @DisplayName("should generate requestId when header is missing")
        void shouldGenerateWhenHeaderMissing() throws Exception {
            // Given
            var capturedRequestId = new AtomicReference<String>();
            FilterChain chain = (req, res) -> capturedRequestId.set(MDC.get(MdcFilter.REQUEST_ID));

            // When
            filter.doFilterInternal(request, response, chain);

            // Then
            assertThat(capturedRequestId.get()).isNotNull().hasSize(8); // UUID substring(0, 8)
        }

        @Test
        @DisplayName("should generate requestId when header is blank")
        void shouldGenerateWhenHeaderBlank() throws Exception {
            // Given
            request.addHeader("X-Request-ID", "   ");
            var capturedRequestId = new AtomicReference<String>();
            FilterChain chain = (req, res) -> capturedRequestId.set(MDC.get(MdcFilter.REQUEST_ID));

            // When
            filter.doFilterInternal(request, response, chain);

            // Then
            assertThat(capturedRequestId.get()).isNotNull().hasSize(8);
        }

        @Test
        @DisplayName("should echo requestId in response header")
        void shouldEchoInResponseHeader() throws Exception {
            // Given
            request.addHeader("X-Request-ID", "echo-me-123");
            FilterChain chain = (req, res) -> {};

            // When
            filter.doFilterInternal(request, response, chain);

            // Then
            assertThat(response.getHeader("X-Request-ID")).isEqualTo("echo-me-123");
        }

        @Test
        @DisplayName("should echo generated requestId in response header")
        void shouldEchoGeneratedInResponseHeader() throws Exception {
            // Given
            FilterChain chain = (req, res) -> {};

            // When
            filter.doFilterInternal(request, response, chain);

            // Then
            assertThat(response.getHeader("X-Request-ID")).isNotNull().hasSize(8);
        }
    }

    @Nested
    @DisplayName("clientIp")
    class ClientIp {

        @Test
        @DisplayName("should set clientIp from remoteAddr")
        void shouldSetClientIpFromRemoteAddr() throws Exception {
            // Given - MockHttpServletRequest defaults to 127.0.0.1
            var capturedClientIp = new AtomicReference<String>();
            FilterChain chain = (req, res) -> capturedClientIp.set(MDC.get(MdcFilter.CLIENT_IP));

            // When
            filter.doFilterInternal(request, response, chain);

            // Then
            assertThat(capturedClientIp.get()).isEqualTo("127.0.0.1");
        }
    }

    @Nested
    @DisplayName("MDC cleanup")
    class MdcCleanup {

        @Test
        @DisplayName("should clear MDC after successful request")
        void shouldClearMdcAfterSuccess() throws Exception {
            // Given
            request.addHeader("X-Request-ID", "will-be-cleared");
            FilterChain chain = (req, res) -> {
                // Verify MDC is set during chain
                assertThat(MDC.get(MdcFilter.REQUEST_ID)).isEqualTo("will-be-cleared");
            };

            // When
            filter.doFilterInternal(request, response, chain);

            // Then - MDC should be cleared after filter completes
            assertThat(MDC.get(MdcFilter.REQUEST_ID)).isNull();
            assertThat(MDC.get(MdcFilter.CLIENT_IP)).isNull();
        }

        @Test
        @DisplayName("should clear MDC even when chain throws exception")
        void shouldClearMdcOnException() {
            // Given
            request.addHeader("X-Request-ID", "exception-case");
            FilterChain chain = (req, res) -> {
                throw new ServletException("simulated failure");
            };

            // When / Then
            assertThatThrownBy(() -> filter.doFilterInternal(request, response, chain))
                    .isInstanceOf(ServletException.class);

            // MDC should still be cleared
            assertThat(MDC.get(MdcFilter.REQUEST_ID)).isNull();
            assertThat(MDC.get(MdcFilter.CLIENT_IP)).isNull();
        }
    }

    @Nested
    @DisplayName("setUserId")
    class SetUserId {

        @Test
        @DisplayName("should add userId to MDC")
        void shouldAddUserIdToMdc() {
            // When
            MdcFilter.setUserId("user-456");

            // Then
            assertThat(MDC.get(MdcFilter.USER_ID)).isEqualTo("user-456");
        }

        @Test
        @DisplayName("should not add null userId")
        void shouldNotAddNullUserId() {
            // When
            MdcFilter.setUserId(null);

            // Then
            assertThat(MDC.get(MdcFilter.USER_ID)).isNull();
        }

        @Test
        @DisplayName("should not add blank userId")
        void shouldNotAddBlankUserId() {
            // When
            MdcFilter.setUserId("   ");

            // Then
            assertThat(MDC.get(MdcFilter.USER_ID)).isNull();
        }
    }
}
