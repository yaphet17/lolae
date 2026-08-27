package io.lolae.api.backlog;

/**
 * Gemini's pairwise dedup judgment (FR-5.1): does a new feature request describe the *same* underlying
 * ask as an existing ticket? Structured-output contract for {@code LanguageModel.generate}. Conservative
 * by design — {@code sameRequest} must be true (and the embedding distance below threshold) before A4
 * comments on an existing ticket instead of creating a new one.
 */
public record DedupVerdict(boolean sameRequest, String reasoning) {
}
