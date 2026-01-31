package io.github.myersadamk.quotive.domain.label.taxonomy;

import java.util.UUID;

/**
 * Thrown when a label is not found during taxonomy operations.
 */
public class LabelNotFoundException extends RuntimeException {

    private final UUID labelId;

    public LabelNotFoundException(UUID labelId) {
        super("Label not found: %s".formatted(labelId));
        this.labelId = labelId;
    }

    public UUID getLabelId() {
        return labelId;
    }
}
