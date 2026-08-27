package io.lolae.api.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * DRY_RUN toggle (FR-5.3, DC-3). Read only by the {@code log} side-effect adapters, which report it via
 * their {@code simulated()} capability so agents can mark ledger actions simulated without branching on
 * a flag. Because the ticket/messenger providers already default to {@code log}, setting
 * {@code lolae.dry-run=true} alone yields a full simulated run with no external calls.
 */
@ConfigurationProperties(prefix = "lolae")
public record DryRunProperties(@DefaultValue("false") boolean dryRun) {
}
