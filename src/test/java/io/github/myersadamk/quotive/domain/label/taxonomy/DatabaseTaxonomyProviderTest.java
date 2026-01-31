package io.github.myersadamk.quotive.domain.label.taxonomy;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.myersadamk.quotive.data.repository.LabelRepository;
import io.github.myersadamk.quotive.domain.label.model.Label;
import io.github.myersadamk.quotive.test.DataJooqTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@DataJooqTest
@Import({DatabaseTaxonomyProvider.class, LabelRepository.class})
class DatabaseTaxonomyProviderTest {

    @Autowired
    DatabaseTaxonomyProvider provider;

    @Autowired
    LabelRepository labelRepository;

    @BeforeEach
    void setUp() {
        labelRepository.deleteAll();
    }

    @Nested
    class LoadAllowedValues {

        @Test
        void shouldReturnEmptyMapWhenNoLabels() {
            var values = provider.loadAllowedValues();

            assertThat(values).isEmpty();
        }

        @Test
        void shouldGroupValuesByPillar() {
            labelRepository.save(Label.builder()
                    .key("mood.calm")
                    .displayName("Calm")
                    .category("mood")
                    .build());
            labelRepository.save(Label.builder()
                    .key("mood.joyful")
                    .displayName("Joyful")
                    .category("mood")
                    .build());
            labelRepository.save(Label.builder()
                    .key("tone.serious")
                    .displayName("Serious")
                    .category("tone")
                    .build());

            var values = provider.loadAllowedValues();

            assertThat(values).containsOnlyKeys("mood", "tone");
            assertThat(values.get("mood")).containsExactlyInAnyOrder("calm", "joyful");
            assertThat(values.get("tone")).containsExactly("serious");
        }
    }

    @Nested
    class AddValue {

        @Test
        void shouldInsertNewLabel() {
            var label = provider.addValue("mood", "tranquil", "Mood");

            assertThat(label.id()).isNotNull();
            assertThat(label.data().key()).isEqualTo("mood.tranquil");
            assertThat(label.data().category()).isEqualTo("mood");
        }

        @Test
        void shouldReturnExistingLabelOnDuplicate() {
            var first = provider.addValue("mood", "tranquil", "Mood");
            var second = provider.addValue("mood", "tranquil", "Mood");

            assertThat(second.id()).isEqualTo(first.id());
        }

        @Test
        void shouldHandleConcurrentInserts() {
            // Simulated by calling twice - real concurrency tested via integration
            provider.addValue("mood", "tranquil", "Mood");
            var result = provider.addValue("mood", "tranquil", "Mood");

            assertThat(result).isNotNull();
            assertThat(labelRepository.count()).isEqualTo(1);
        }
    }
}
