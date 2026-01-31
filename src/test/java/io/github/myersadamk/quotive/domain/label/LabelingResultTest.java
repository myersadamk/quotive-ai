package io.github.myersadamk.quotive.domain.label;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class LabelingResultTest {

    static final UUID QUOTE_ID = UUID.randomUUID();
    static final String PILLAR = "mood";
    static final String RATIONALE = "The quote expresses a calm sentiment";

    @Nested
    class SuccessFactory {

        @Test
        void shouldCreateSuccessfulResult() {
            var result = LabelingResult.success(QUOTE_ID, PILLAR, "calm", false, RATIONALE);

            assertThat(result.quoteId()).isEqualTo(QUOTE_ID);
            assertThat(result.pillar()).isEqualTo(PILLAR);
            assertThat(result.value()).isEqualTo("calm");
            assertThat(result.isNewLabel()).isFalse();
            assertThat(result.rationale()).isEqualTo(RATIONALE);
            assertThat(result.error()).isNull();
            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        void shouldIndicateNewLabel() {
            var result = LabelingResult.success(QUOTE_ID, PILLAR, "serene", true, RATIONALE);

            assertThat(result.isNewLabel()).isTrue();
            assertThat(result.isSuccess()).isTrue();
        }
    }

    @Nested
    class FailureFactory {

        @Test
        void shouldCreateFailureResult() {
            var result = LabelingResult.failure(QUOTE_ID, PILLAR, "LLM timeout");

            assertThat(result.quoteId()).isEqualTo(QUOTE_ID);
            assertThat(result.pillar()).isEqualTo(PILLAR);
            assertThat(result.value()).isNull();
            assertThat(result.isNewLabel()).isFalse();
            assertThat(result.error()).isEqualTo("LLM timeout");
            assertThat(result.isSuccess()).isFalse();
        }
    }

    @Nested
    class IsSuccess {

        @Test
        void shouldReturnTrueWhenValuePresentAndNoError() {
            var result = new LabelingResult(QUOTE_ID, PILLAR, "calm", false, RATIONALE, null);
            assertThat(result.isSuccess()).isTrue();
        }

        @Test
        void shouldReturnFalseWhenErrorPresent() {
            var result = new LabelingResult(QUOTE_ID, PILLAR, null, false, null, "error");
            assertThat(result.isSuccess()).isFalse();
        }

        @Test
        void shouldReturnFalseWhenValueNull() {
            var result = new LabelingResult(QUOTE_ID, PILLAR, null, false, null, null);
            assertThat(result.isSuccess()).isFalse();
        }
    }
}
