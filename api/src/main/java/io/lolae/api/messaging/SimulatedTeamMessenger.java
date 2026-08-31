package io.lolae.api.messaging;

/** Delegates but always reports {@code simulated()}, so an unconnected account's ledger stays truthful. */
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
