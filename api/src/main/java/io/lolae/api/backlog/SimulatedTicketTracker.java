package io.lolae.api.backlog;

import java.util.List;

/**
 * Wraps another {@link TicketTracker} but always reports {@link #simulated()} as true. The tenant
 * resolver uses it as the fallback for a run whose owner has not connected Jira: nothing real is filed,
 * so the ledger must record the action as simulated (never as a real Jira write) even in a non-dry-run
 * deployment.
 */
public final class SimulatedTicketTracker implements TicketTracker {

    private final TicketTracker delegate;

    public SimulatedTicketTracker(TicketTracker delegate) {
        this.delegate = delegate;
    }

    @Override
    public List<Ticket> search(TicketQuery query) {
        return delegate.search(query);
    }

    @Override
    public TicketRef create(TicketRequest request) {
        return delegate.create(request);
    }

    @Override
    public void comment(String ticketKey, String comment) {
        delegate.comment(ticketKey, comment);
    }

    @Override
    public void addLabels(String ticketKey, List<String> labels) {
        delegate.addLabels(ticketKey, labels);
    }

    @Override
    public boolean simulated() {
        return true;
    }
}
