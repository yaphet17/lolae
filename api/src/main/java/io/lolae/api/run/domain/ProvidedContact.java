package io.lolae.api.run.domain;

/** An attendee detail supplied with a manual upload — the parity for what Meet reads off the calendar event. */
public record ProvidedContact(String name, String email) {
}
