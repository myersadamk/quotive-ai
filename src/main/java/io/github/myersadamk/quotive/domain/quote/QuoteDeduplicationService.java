package io.github.myersadamk.quotive.domain.quote;

import io.github.myersadamk.quotive.domain.quote.model.Quote;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Service for quote deduplication using SHA-256 hashing.
 * Provides a clean extension point for future deduplication strategies.
 */
@Service
public class QuoteDeduplicationService {

    /**
     * Compute deduplication key for a quote.
     * Uses SHA-256 of normalized text (trimmed, lowercased).
     * This is the extension point for future deduplication strategies.
     *
     * @param quote the quote
     * @return hex-encoded deduplication key (64 characters)
     */
    public String computeKey(Quote quote) {
        String text = quote.text() == null ? "" : quote.text();
        String normalized = text.trim().toLowerCase(Locale.ROOT);
        return sha256Hex(normalized);
    }

    /**
     * Filter quotes to only those not in the existing set.
     *
     * @param quotes list of quotes to filter
     * @param existingKeys set of keys for existing quotes
     * @return list of quotes that are new (not in existingKeys)
     */
    public List<Quote> filterNew(List<Quote> quotes, Set<String> existingKeys) {
        return quotes.stream()
                .filter(q -> !existingKeys.contains(computeKey(q)))
                .toList();
    }

    private String sha256Hex(String input) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
        byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
        return bytesToHex(hash);
    }

    private String bytesToHex(byte[] bytes) {
        var result = new StringBuilder();
        for (byte b : bytes) {
            result.append(String.format("%02x", b));
        }
        return result.toString();
    }
}
