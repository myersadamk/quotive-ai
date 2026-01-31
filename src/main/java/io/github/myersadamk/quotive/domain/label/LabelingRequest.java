package io.github.myersadamk.quotive.domain.label;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.domain.quote.QuoteLabelingService;
import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.util.UUID;

/**
 * Request to label a single quote for a single pillar.
 *
 * <p>This is the atomic unit of labeling - one quote, one pillar.
 * The {@link QuoteLabelingService} orchestrates multiple requests in parallel.
 *
 * @param quote the quote entity to label
 * @param pillar the taxonomy pillar to label for (e.g., "mood", "tone")
 */
public record LabelingRequest(Entity<UUID, Quote> quote, String pillar) {}
