package io.lolae.api.ingestion.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class TranscriptRequest {

    @NotBlank(message = "content must not be blank")
    private String content;

    private Instant occurredAt;

    @Valid
    private List<Attendee> attendees = new ArrayList<>();

    public String getContent() {
        return content;
    }

    public TranscriptRequest setContent(String content) {
        this.content = content;
        return this;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public TranscriptRequest setOccurredAt(Instant occurredAt) {
        this.occurredAt = occurredAt;
        return this;
    }

    public List<Attendee> getAttendees() {
        return attendees == null ? List.of() : attendees;
    }

    public TranscriptRequest setAttendees(List<Attendee> attendees) {
        this.attendees = attendees;
        return this;
    }

    public static class Attendee {

        private String name;

        @Email(message = "attendee email must be a valid address")
        private String email;

        public String getName() {
            return name;
        }

        public Attendee setName(String name) {
            this.name = name;
            return this;
        }

        public String getEmail() {
            return email;
        }

        public Attendee setEmail(String email) {
            this.email = email;
            return this;
        }
    }
}
