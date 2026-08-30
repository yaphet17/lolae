package io.lolae.api.messaging;

/**
 * Wraps another {@link TeamMessenger} but always reports {@link #simulated()} as true. The tenant
 * resolver uses it as the fallback for a run whose owner has not connected Slack: nothing is really
 * posted, so the ledger must record the briefing as simulated (never as a real Slack post) even in a
 * non-dry-run deployment.
 */
public final class SimulatedTeamMessenger implements TeamMessenger {

    private final TeamMessenger delegate;

    public SimulatedTeamMessenger(TeamMessenger delegate) {
        this.delegate = delegate;
    }

    @Override
    public MessageRef post(String channel, TeamMessage message) {
        return delegate.post(channel, message);
    }

    @Override
    public boolean simulated() {
        return true;
    }
}
