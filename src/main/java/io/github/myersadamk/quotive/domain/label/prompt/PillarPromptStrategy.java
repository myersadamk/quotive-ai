package io.github.myersadamk.quotive.domain.label.prompt;

import io.github.myersadamk.quotive.domain.quote.model.Quote;

/**
 * Strategy for building prompts for a single pillar.
 */
public interface PillarPromptStrategy {

    /**
     * Build the prompt text for labeling a quote on this pillar.
     *
     * @param quote the quote to label
     * @return the prompt text
     */
    String buildPrompt(Quote quote);

    /**
     * The pillar this strategy handles.
     */
    String pillar();
}
