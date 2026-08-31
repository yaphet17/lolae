package io.lolae.api.backlog;

import java.util.List;

/** Delegates but always reports {@code simulated()}, so an unconnected owner's ledger stays truthful. */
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
