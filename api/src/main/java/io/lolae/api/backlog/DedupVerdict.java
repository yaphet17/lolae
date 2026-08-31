package io.lolae.api.backlog;

public record DedupVerdict(boolean sameRequest, String reasoning) {
}
