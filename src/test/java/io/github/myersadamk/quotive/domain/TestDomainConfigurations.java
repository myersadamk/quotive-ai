package io.github.myersadamk.quotive.domain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.myersadamk.quotive.api.filter.auth.CurrentUserProvider;
import io.github.myersadamk.quotive.api.filter.auth.UserResolutionFilter;
import io.github.myersadamk.quotive.api.filter.auth.UserResolutionService;
import io.github.myersadamk.quotive.api.filter.ratelimit.RateLimitFilter;
import io.github.myersadamk.quotive.api.filter.ratelimit.RateLimitService;
import io.github.myersadamk.quotive.api.filter.ratelimit.RateLimitService.RateLimitResult;
import io.github.myersadamk.quotive.api.filter.ratelimit.RateLimitTier;
import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.entity.EntityMetadata;
import io.github.myersadamk.quotive.data.parse.MultipartCsvParser;
import io.github.myersadamk.quotive.data.repository.QuoteRepository;
import io.github.myersadamk.quotive.domain.label.LabelRegistry;
import io.github.myersadamk.quotive.domain.label.taxonomy.LabelEmbeddingService;
import io.github.myersadamk.quotive.domain.label.taxonomy.TaxonomyService;
import io.github.myersadamk.quotive.domain.quote.BatchQuoteImporter;
import io.github.myersadamk.quotive.domain.quote.BundleExporter;
import io.github.myersadamk.quotive.domain.quote.QuoteLabelingService;
import io.github.myersadamk.quotive.domain.quote.normalize.QuoteNormalizationService;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.time.Instant;
import java.util.UUID;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Test configuration providing mocked domain layer dependencies.
 *
 * <p>Organized by domain feature with inner configuration classes for selective imports:
 * <ul>
 *   <li>{@link QuoteConfiguration} - Quote import, repository, and batch operations</li>
 *   <li>{@link LabelConfiguration} - Label assignment and connection services</li>
 *   <li>{@link LabelingConfiguration} - AI-powered labeling services</li>
 *   <li>{@link ParsingConfiguration} - CSV parsing and transformation</li>
 *   <li>{@link AuthConfiguration} - User resolution and authentication context</li>
 * </ul>
 *
 * <p>Usage examples:
 * <pre>
 * // Import all mocks (backward compatible):
 * {@code @Import(MockedDomainConfiguration.class)}
 *
 * // Import only quote-related mocks:
 * {@code @Import(MockedDomainConfiguration.QuoteConfiguration.class)}
 *
 * // Import multiple specific domains:
 * {@code @Import({MockedDomainConfiguration.QuoteConfiguration.class,
 *        MockedDomainConfiguration.ParsingConfiguration.class})}
 * </pre>
 */
@TestConfiguration
public class TestDomainConfigurations {

    /**
     * Quote domain mocks: import, repository, and batch operations.
     */
    @TestConfiguration
    public static class QuoteConfiguration {

        @Bean
        public BatchQuoteImporter batchQuoteImporter() {
            // Use a mock so controller import tests can stub importFromMultipartCsv().
            return mock(BatchQuoteImporter.class);
        }

        @Bean
        public QuoteRepository quoteRepository() {
            return mock(QuoteRepository.class);
        }

        @Bean
        public BundleExporter bundleExporter() {
            return mock(BundleExporter.class);
        }
    }

    /**
     * Label domain mocks: label assignment and quote-label connections.
     */
    @TestConfiguration
    public static class LabelConfiguration {

        @Bean
        public LabelRegistry labelAssignmentService() {
            return mock(LabelRegistry.class);
        }
    }

    /**
     * Labeling domain mocks: AI-powered labeling orchestration.
     */
    @TestConfiguration
    public static class LabelingConfiguration {

        @Bean
        public QuoteLabelingService labelingService() {
            return mock(QuoteLabelingService.class);
        }

        @Bean
        public LabelEmbeddingService labelEmbeddingService() {
            return mock(LabelEmbeddingService.class);
        }
    }

    /**
     * Parsing domain mocks: CSV and multipart file parsing.
     */
    @TestConfiguration
    public static class ParsingConfiguration {

        @Bean
        public MultipartCsvParser multipartCsvTransformer() {
            return mock(MultipartCsvParser.class);
        }
    }

    /**
     * Auth domain mocks: user resolution and authentication context.
     *
     * <p>Provides mocks for the user resolution chain used by SecurityConfig.
     * Required for @WebMvcTest slice tests that import SecurityConfig.
     *
     * <p>The UserResolutionService mock is pre-configured to return a test user
     * for any external ref, allowing the UserResolutionFilter to complete normally.
     */
    @TestConfiguration
    public static class AuthConfiguration {

        /** Fixed test user ID for consistent test behavior. */
        public static final UUID TEST_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

        @Bean
        public UserResolutionService userResolutionService() {
            var mock = mock(UserResolutionService.class);
            // Configure mock to return a test user for any external ref
            var testUser = new Entity<>(
                    TEST_USER_ID,
                    UserProfile.builder()
                            .externalRef("test-user")
                            .langPref("en")
                            .build(),
                    new EntityMetadata(Instant.now(), Instant.now(), true));
            when(mock.resolveUser(anyString())).thenReturn(testUser);
            return mock;
        }

        @Bean
        public CurrentUserProvider currentUserProvider() {
            return mock(CurrentUserProvider.class);
        }

        @Bean
        public UserResolutionFilter userResolutionFilter(
                UserResolutionService userResolutionService, CurrentUserProvider currentUserProvider) {
            return new UserResolutionFilter(userResolutionService, currentUserProvider);
        }

        @Bean
        public RateLimitService rateLimitService() {
            var mock = mock(RateLimitService.class);
            // Configure mock to always allow requests
            when(mock.tryConsume(anyString(), any(RateLimitTier.class), anyBoolean()))
                    .thenReturn(RateLimitResult.allowed(Long.MAX_VALUE));
            return mock;
        }

        @Bean
        public RateLimitFilter rateLimitFilter(RateLimitService rateLimitService) {
            return new RateLimitFilter(rateLimitService);
        }
    }

    /**
     * Taxonomy domain mocks: taxonomy service for label deduplication and health.
     */
    @TestConfiguration
    public static class TaxonomyConfiguration {

        @Bean
        public TaxonomyService taxonomyService() {
            return mock(TaxonomyService.class);
        }
    }

    /**
     * Normalization domain mocks: quote normalization service.
     */
    @TestConfiguration
    public static class NormalizationConfiguration {

        @Bean
        public QuoteNormalizationService quoteNormalizationService() {
            return mock(QuoteNormalizationService.class);
        }
    }
}
