package io.github.myersadamk.quotive.api.adapter.graphql.controller;

import static net.logstash.logback.argument.StructuredArguments.kv;

import io.github.myersadamk.quotive.api.adapter.graphql.model.FeedbackModel;
import io.github.myersadamk.quotive.api.filter.auth.CurrentUserProvider;
import io.github.myersadamk.quotive.data.repository.UserFeedbackRepository;
import io.github.myersadamk.quotive.domain.user.UserFeedback;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;

/**
 * GraphQL controller for feedback mutations.
 *
 * <p>All mutations require authentication. User identity is derived from the
 * security context via CurrentUserProvider, not from client input.
 */
@Slf4j
@RequiredArgsConstructor
@Controller
public class FeedbackMutationController {

    private final CurrentUserProvider currentUserProvider;
    private final UserFeedbackRepository userFeedbackRepository;

    /**
     * Submit feedback on a quote.
     *
     * @param quoteId the quote ID
     * @param reaction the reaction type (UPVOTE, DOWNVOTE, FAVORITE)
     * @return the saved feedback
     */
    @MutationMapping
    @PreAuthorize("isAuthenticated()")
    public FeedbackModel submitFeedback(@Argument String quoteId, @Argument String reaction) {
        var user = currentUserProvider
                .getCurrentUser()
                .orElseThrow(() -> new AccessDeniedException("Authentication required"));

        UUID quoteUuid = UUID.fromString(quoteId);
        String event = mapReactionToEvent(reaction);

        log.info(
                "Submitting feedback {} {} {} {}",
                kv("userId", user.id()),
                kv("quoteId", quoteUuid),
                kv("reaction", reaction),
                kv("event", event));

        var feedback = UserFeedback.builder()
                .userId(user.id())
                .quoteId(quoteUuid)
                .event(event)
                .strength(1.0f)
                .build();

        var saved = userFeedbackRepository.save(feedback);

        return FeedbackModel.of(saved.quoteId(), reaction, saved.createdAt());
    }

    /**
     * Map GraphQL Reaction enum to database event string.
     */
    private String mapReactionToEvent(String reaction) {
        return switch (reaction) {
            case "UPVOTE" -> "like";
            case "DOWNVOTE" -> "dislike";
            case "FAVORITE" -> "save";
            default -> throw new IllegalArgumentException("Unknown reaction: " + reaction);
        };
    }
}
