/**
 * Entity metadata and wrapper classes for persistence layer.
 *
 * <p>This package contains the infrastructure for wrapping domain models
 * (from {@link io.github.myersadamk.quotive.domain.model}) with persistence
 * metadata like IDs and timestamps.
 *
 * <h3>Key Classes:</h3>
 * <ul>
 *   <li>{@link io.github.myersadamk.quotive.data.entity.Entity} - Generic wrapper combining domain data with metadata</li>
 *   <li>{@link io.github.myersadamk.quotive.data.entity.EntityMetadata} - Audit timestamps (created_at, updated_at)</li>
 * </ul>
 *
 * <p><b>Domain models have been moved to:</b> {@code io.github.myersadamk.quote.iq.domain.model}
 */
package io.github.myersadamk.quotive.data.entity;
