package io.github.myersadamk.quotive.api.adapter.graphql;

import io.github.myersadamk.quotive.api.adapter.graphql.dataloader.DataLoaderConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/**
 * Configuration for GraphQL API layer.
 * Enabled when:
 * - GraphQL dependencies are on the classpath
 * - quoteiq.graphql.enabled=true (default: true)
 *
 * <p>Imports DataLoaderConfiguration to register centralized DataLoaders.
 */
@Configuration
@ConditionalOnClass(name = "org.springframework.graphql.GraphQlService")
@ConditionalOnProperty(prefix = "quoteiq.graphql", name = "enabled", havingValue = "true", matchIfMissing = true)
@Import(DataLoaderConfiguration.class)
public class GraphQlConfiguration {}
