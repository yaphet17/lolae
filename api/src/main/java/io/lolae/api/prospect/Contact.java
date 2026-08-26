package io.lolae.api.prospect;

/** A person seen on a call (FR-4.1 "contacts seen"), stored in the prospect's contacts JSONB. */
public record Contact(String name, String role) {
}
