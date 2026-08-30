package io.lolae.api.integration.meet;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Derives the external attendee domains from a meeting's calendar attendees — the prospect side of the
 * call. External = every attendee domain other than the connected user's own (the rep's) domain, so
 * internal colleagues never look like a prospect. Empty when no external domain is present, which the
 * ingestion flow treats as "hold in pending-mapping, don't guess" (US-3).
 */
final class AttendeeDomains {

    private AttendeeDomains() {
    }

    static Set<String> external(Collection<String> attendeeEmails, String ownEmail) {
        String ownDomain = domainOf(ownEmail);
        Set<String> domains = new LinkedHashSet<>();
        if (attendeeEmails != null) {
            for (String email : attendeeEmails) {
                String domain = domainOf(email);
                if (domain != null && !domain.equals(ownDomain)) {
                    domains.add(domain);
                }
            }
        }
        return domains;
    }

    private static String domainOf(String email) {
        if (email == null) {
            return null;
        }
        int at = email.indexOf('@');
        if (at < 0 || at == email.length() - 1) {
            return null;
        }
        return email.substring(at + 1).trim().toLowerCase(Locale.ROOT);
    }
}
