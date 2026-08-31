package io.lolae.api.integration.meet;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AttendeeDomainsTest {

    @Test
    void keepsExternalDomains_dropsTheRepsOwnDomain() {
        List<String> attendees = List.of("rep@vendor.com", "jane@acme.com", "sam@acme.com", "ally@vendor.com");
        assertThat(AttendeeDomains.external(attendees, "rep@vendor.com")).containsExactly("acme.com");
    }

    @Test
    void isCaseInsensitive_andSkipsMalformedAddresses() {
        List<String> attendees = List.of("Jane@ACME.com", "not-an-email", "bob@");
        assertThat(AttendeeDomains.external(attendees, "rep@vendor.com")).containsExactly("acme.com");
    }

    @Test
    void repOnlyCall_hasNoExternalDomains() {
        assertThat(AttendeeDomains.external(List.of("rep@vendor.com", "boss@vendor.com"), "rep@vendor.com"))
                .isEmpty();
    }
}
