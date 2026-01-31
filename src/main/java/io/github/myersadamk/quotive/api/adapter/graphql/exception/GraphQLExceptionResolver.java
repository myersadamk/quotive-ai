package io.github.myersadamk.quotive.api.adapter.graphql.exception;

import static net.logstash.logback.argument.StructuredArguments.kv;

import graphql.GraphQLError;
import graphql.GraphqlErrorBuilder;
import graphql.schema.DataFetchingEnvironment;
import io.github.myersadamk.quotive.domain.embed.EmbeddingNotFoundException;
import io.github.myersadamk.quotive.domain.embed.EmbeddingsNotReadyException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.graphql.execution.DataFetcherExceptionResolverAdapter;
import org.springframework.graphql.execution.ErrorType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;

/**
 * Central exception resolver for top-level GraphQL query/mutation failures.
 *
 * <p>Handles exceptions that escape resolver methods and converts them to
 * GraphQL-friendly error responses. Ensures structured logging and prevents
 * internal error details from leaking to clients.
 *
 * <p><strong>Scope:</strong> Top-level query/mutation exceptions only.
 * Field-level selection failures should be handled locally with
 * {@code .exceptionally(...)} to return empty lists/nulls.
 *
 * <p><strong>Error Types:</strong>
 * <ul>
 *   <li>BAD_REQUEST: Malformed input (invalid UUID, null required fields)</li>
 *   <li>NOT_FOUND: Entity doesn't exist</li>
 *   <li>FORBIDDEN: User authenticated but not authorized for the operation</li>
 *   <li>UNAUTHORIZED: Authentication required but not provided</li>
 *   <li>INTERNAL_ERROR: Unexpected failures (database errors, etc.)</li>
 * </ul>
 */
@Slf4j
@RequiredArgsConstructor
@Component
public class GraphQLExceptionResolver extends DataFetcherExceptionResolverAdapter {

    @Override
    protected GraphQLError resolveToSingleError(Throwable ex, DataFetchingEnvironment env) {
        String operationName = env.getOperationDefinition().getName();
        String fieldName = env.getField().getName();

        // Handle specific exception types
        switch (ex) {
            // Handle embedding not found (quote hasn't been embedded yet)
            case EmbeddingNotFoundException embeddingNotFound -> {
                log.info(
                        "Embedding not found for quote in GraphQL request",
                        kv("operationName", operationName),
                        kv("fieldName", fieldName),
                        kv("quoteId", embeddingNotFound.getQuoteId()));

                return GraphqlErrorBuilder.newError()
                        .errorType(ErrorType.NOT_FOUND)
                        .message(embeddingNotFound.getMessage())
                        .path(env.getExecutionStepInfo().getPath())
                        .location(env.getField().getSourceLocation())
                        .build();
            }

            // Handle embeddings not ready (background job hasn't run yet)
            case EmbeddingsNotReadyException notReady -> {
                log.info(
                        "Search attempted before embeddings ready",
                        kv("operationName", operationName),
                        kv("fieldName", fieldName));

                return GraphqlErrorBuilder.newError()
                        .errorType(ErrorType.INTERNAL_ERROR)
                        .message(notReady.getMessage())
                        .extensions(Map.of("retryable", true))
                        .path(env.getExecutionStepInfo().getPath())
                        .location(env.getField().getSourceLocation())
                        .build();
            }

            // Handle UUID parsing errors
            case IllegalArgumentException illegalArgumentException
            when ex.getMessage() != null && ex.getMessage().contains("UUID") -> {
                log.warn(
                        "Invalid UUID format in GraphQL request {}",
                        kv("operationName", operationName),
                        kv("fieldName", fieldName),
                        kv("error", ex.getMessage()));

                return GraphqlErrorBuilder.newError()
                        .errorType(ErrorType.BAD_REQUEST)
                        .message("Invalid ID format: expected UUID")
                        .path(env.getExecutionStepInfo().getPath())
                        .location(env.getField().getSourceLocation())
                        .build();
            }

            // Handle illegal argument exceptions (validation failures)
            case IllegalArgumentException illegalArgumentException -> {
                log.warn(
                        "Invalid argument in GraphQL request {}",
                        kv("operationName", operationName),
                        kv("fieldName", fieldName),
                        kv("error", ex.getMessage()));

                return GraphqlErrorBuilder.newError()
                        .errorType(ErrorType.BAD_REQUEST)
                        .message("Invalid argument: " + ex.getMessage())
                        .path(env.getExecutionStepInfo().getPath())
                        .location(env.getField().getSourceLocation())
                        .build();
            }

            // Handle null pointer exceptions (likely misconfiguration or missing data)
            case NullPointerException nullPointerException -> {
                log.error(
                        "Null pointer exception in GraphQL resolver {}",
                        kv("operationName", operationName),
                        kv("fieldName", fieldName),
                        kv("error", ex.getMessage()),
                        ex);

                return GraphqlErrorBuilder.newError()
                        .errorType(ErrorType.INTERNAL_ERROR)
                        .message("An internal error occurred")
                        .path(env.getExecutionStepInfo().getPath())
                        .location(env.getField().getSourceLocation())
                        .build();
            }

            // Handle authorization failures (user authenticated but not permitted)
            case AccessDeniedException accessDenied -> {
                log.info(
                        "Access denied in GraphQL request {}",
                        kv("operationName", operationName),
                        kv("fieldName", fieldName),
                        kv("error", ex.getMessage()));

                return GraphqlErrorBuilder.newError()
                        .errorType(ErrorType.FORBIDDEN)
                        .message("Access denied: " + ex.getMessage())
                        .path(env.getExecutionStepInfo().getPath())
                        .location(env.getField().getSourceLocation())
                        .build();
            }

            // Handle authentication failures (user not authenticated)
            case AuthenticationException authException -> {
                log.info(
                        "Authentication required for GraphQL request {}",
                        kv("operationName", operationName),
                        kv("fieldName", fieldName),
                        kv("error", ex.getMessage()));

                return GraphqlErrorBuilder.newError()
                        .errorType(ErrorType.UNAUTHORIZED)
                        .message("Authentication required")
                        .path(env.getExecutionStepInfo().getPath())
                        .location(env.getField().getSourceLocation())
                        .build();
            }
            default -> {}
        }

        // All other exceptions (database errors, etc.)
        log.error(
                "Unhandled exception in GraphQL resolver {}",
                kv("operationName", operationName),
                kv("fieldName", fieldName),
                kv("exceptionType", ex.getClass().getSimpleName()),
                kv("error", ex.getMessage()),
                ex);

        return GraphqlErrorBuilder.newError()
                .errorType(ErrorType.INTERNAL_ERROR)
                .message("An unexpected error occurred")
                .path(env.getExecutionStepInfo().getPath())
                .location(env.getField().getSourceLocation())
                .build();
    }
}
