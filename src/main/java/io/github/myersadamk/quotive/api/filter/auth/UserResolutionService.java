package io.github.myersadamk.quotive.api.filter.auth;

import static net.logstash.logback.argument.StructuredArguments.keyValue;

import io.github.myersadamk.quotive.data.entity.Entity;
import io.github.myersadamk.quotive.data.repository.UserRepository;
import io.github.myersadamk.quotive.domain.user.UserProfile;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service for resolving external identity references to internal users.
 *
 * <p>Implements just-in-time (JIT) provisioning: if a user with the given
 * external reference doesn't exist, one is created automatically.
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class UserResolutionService {

    private final UserRepository userRepository;

    /**
     * Resolve an external reference to an internal user.
     *
     * <p>If the user exists, returns them. If not, creates a new user
     * with default settings (JIT provisioning).
     *
     * @param externalRef the external identity reference (e.g., Auth0 subject)
     * @return the resolved or newly created user entity
     */
    @Transactional
    public Entity<UUID, UserProfile> resolveUser(String externalRef) {
        return userRepository.findByExternalRef(externalRef).orElseGet(() -> {
            log.info("JIT provisioning new user", keyValue("externalRef", externalRef));
            var profile = UserProfile.builder().externalRef(externalRef).build();
            return userRepository.saveIfAbsent(profile);
        });
    }
}
