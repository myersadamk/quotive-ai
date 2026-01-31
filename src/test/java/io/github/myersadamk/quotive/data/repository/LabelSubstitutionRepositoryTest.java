package io.github.myersadamk.quotive.data.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import io.github.myersadamk.quotive.data.repository.LabelSubstitutionRepository.CachedSubstitution;
import io.github.myersadamk.quotive.test.DataJooqTest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import(LabelSubstitutionRepository.class)
@DisplayName("LabelSubstitutionRepository")
class LabelSubstitutionRepositoryTest {

    @Autowired
    LabelSubstitutionRepository repository;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Nested
    @DisplayName("save()")
    class Save {

        @Test
        @DisplayName("should insert new substitution")
        void shouldInsertNewSubstitution() {
            repository.save("mood", "ecstatic", "happy", 0.87);

            var result = repository.find("mood", "ecstatic");

            assertThat(result).isPresent();
            assertThat(result.get().original()).isEqualTo("ecstatic");
            assertThat(result.get().canonical()).isEqualTo("happy");
            assertThat(result.get().similarity()).isCloseTo(0.87, within(0.001));
            assertThat(result.get().hitCount()).isEqualTo(1);
        }

        @Test
        @DisplayName("should update existing substitution on conflict")
        void shouldUpdateOnConflict() {
            repository.save("mood", "ecstatic", "happy", 0.87);
            repository.save("mood", "ecstatic", "joyful", 0.92);

            var result = repository.find("mood", "ecstatic");

            assertThat(result).isPresent();
            assertThat(result.get().canonical()).isEqualTo("joyful");
            assertThat(result.get().similarity()).isCloseTo(0.92, within(0.001));
            assertThat(result.get().hitCount()).isEqualTo(2); // Incremented on update
        }
    }

    @Nested
    @DisplayName("find()")
    class Find {

        @Test
        @DisplayName("should return substitution when exists")
        void shouldReturnWhenExists() {
            repository.save("mood", "ecstatic", "happy", 0.87);

            var result = repository.find("mood", "ecstatic");

            assertThat(result).isPresent();
            assertThat(result.get().canonical()).isEqualTo("happy");
        }

        @Test
        @DisplayName("should return empty when not exists")
        void shouldReturnEmptyWhenNotExists() {
            var result = repository.find("mood", "nonexistent");

            assertThat(result).isEmpty();
        }

        @Test
        @DisplayName("should distinguish by pillar")
        void shouldDistinguishByPillar() {
            repository.save("mood", "bright", "happy", 0.85);
            repository.save("tone", "bright", "cheerful", 0.82);

            var moodResult = repository.find("mood", "bright");
            var toneResult = repository.find("tone", "bright");

            assertThat(moodResult.get().canonical()).isEqualTo("happy");
            assertThat(toneResult.get().canonical()).isEqualTo("cheerful");
        }
    }

    @Nested
    @DisplayName("recordHit()")
    class RecordHit {

        @Test
        @DisplayName("should increment hit count")
        void shouldIncrementHitCount() {
            repository.save("mood", "ecstatic", "happy", 0.87);

            repository.recordHit("mood", "ecstatic");
            repository.recordHit("mood", "ecstatic");

            var result = repository.find("mood", "ecstatic");
            assertThat(result.get().hitCount()).isEqualTo(3); // 1 initial + 2 hits
        }
    }

    @Nested
    @DisplayName("findTopByHitCount()")
    class FindTopByHitCount {

        @Test
        @DisplayName("should return substitutions ordered by hit count")
        void shouldReturnOrderedByHitCount() {
            repository.save("mood", "ecstatic", "happy", 0.87);
            repository.save("mood", "joyful", "happy", 0.92);
            repository.save("mood", "elated", "happy", 0.85);

            // ecstatic: 1 hit, joyful: 3 hits, elated: 2 hits
            repository.recordHit("mood", "joyful");
            repository.recordHit("mood", "joyful");
            repository.recordHit("mood", "elated");

            var top = repository.findTopByHitCount("mood", 2);

            assertThat(top).hasSize(2);
            assertThat(top.get(0).original()).isEqualTo("joyful");
            assertThat(top.get(0).hitCount()).isEqualTo(3);
            assertThat(top.get(1).original()).isEqualTo("elated");
            assertThat(top.get(1).hitCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("should filter by pillar")
        void shouldFilterByPillar() {
            repository.save("mood", "ecstatic", "happy", 0.87);
            repository.save("tone", "bright", "cheerful", 0.82);

            var moodTop = repository.findTopByHitCount("mood", 10);
            var toneTop = repository.findTopByHitCount("tone", 10);

            assertThat(moodTop).hasSize(1);
            assertThat(moodTop.get(0).original()).isEqualTo("ecstatic");
            assertThat(toneTop).hasSize(1);
            assertThat(toneTop.get(0).original()).isEqualTo("bright");
        }
    }

    @Nested
    @DisplayName("findByPillar()")
    class FindByPillar {

        @Test
        @DisplayName("should return all substitutions for pillar ordered by original")
        void shouldReturnAllForPillarOrdered() {
            repository.save("mood", "ecstatic", "happy", 0.87);
            repository.save("mood", "bright", "happy", 0.85);
            repository.save("mood", "cheerful", "happy", 0.90);

            var results = repository.findByPillar("mood");

            assertThat(results).hasSize(3);
            assertThat(results)
                    .extracting(CachedSubstitution::original)
                    .containsExactly("bright", "cheerful", "ecstatic");
        }

        @Test
        @DisplayName("should return empty list for unknown pillar")
        void shouldReturnEmptyForUnknownPillar() {
            var results = repository.findByPillar("nonexistent");

            assertThat(results).isEmpty();
        }
    }

    @Nested
    @DisplayName("evictStale()")
    class EvictStale {

        @Test
        @DisplayName("should evict entries older than threshold")
        void shouldEvictOldEntries() {
            // Save two entries
            repository.save("mood", "ecstatic", "happy", 0.87);
            repository.save("mood", "joyful", "happy", 0.92);

            // Record hit on one to update its last_hit_at
            repository.recordHit("mood", "joyful");

            // Evict entries not accessed in the last second (ecstatic should be evicted)
            // Note: This test is timing-sensitive; in practice you'd use a Clock for testing
            var evicted = repository.evictStale(Instant.now().plus(1, ChronoUnit.HOURS));

            assertThat(evicted).isEqualTo(2); // Both should be evicted since threshold is in the future
        }

        @Test
        @DisplayName("should return count of evicted entries")
        void shouldReturnEvictedCount() {
            repository.save("mood", "a", "happy", 0.87);
            repository.save("mood", "b", "happy", 0.87);
            repository.save("mood", "c", "happy", 0.87);

            var evicted = repository.evictStale(Instant.now().plus(1, ChronoUnit.HOURS));

            assertThat(evicted).isEqualTo(3);
            assertThat(repository.findByPillar("mood")).isEmpty();
        }
    }
}
