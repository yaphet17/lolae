package io.lolae.api.integration.slack;

import io.lolae.api.common.security.SecretCipher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * The per-tenant Slack connection lifecycle (multi-tenant SaaS): a user saves their bot token and target
 * channel; the token is encrypted at rest. {@link #toConfig} decrypts a stored connection into the
 * {@link SlackConfig} the adapter runs on, so encryption lives only at this seam.
 */
@Service
public class SlackConnectionService {

    private final SlackConnectionRepository connections;
    private final SecretCipher cipher;

    public SlackConnectionService(SlackConnectionRepository connections, SecretCipher cipher) {
        this.connections = connections;
        this.cipher = cipher;
    }

    /** Creates or replaces the caller's Slack connection, encrypting the bot token. */
    @Transactional
    public SlackConnection connect(String ownerId, String botToken, String defaultChannel) {
        SlackConnection connection = connections.findByOwnerId(ownerId)
                .orElseGet(() -> new SlackConnection().setOwnerId(ownerId));
        connection.setBotToken(cipher.encrypt(botToken.strip()))
                .setDefaultChannel(defaultChannel.strip());
        return connections.save(connection);
    }

    @Transactional(readOnly = true)
    public Optional<SlackConnection> find(String ownerId) {
        return connections.findByOwnerId(ownerId);
    }

    /** Decrypts a stored connection into the settings the adapter runs on. */
    public SlackConfig toConfig(SlackConnection connection) {
        return new SlackConfig(cipher.decrypt(connection.getBotToken()), connection.getDefaultChannel());
    }

    @Transactional
    public void disconnect(String ownerId) {
        connections.findByOwnerId(ownerId).ifPresent(connections::delete);
    }
}
