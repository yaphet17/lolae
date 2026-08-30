package io.lolae.api.integration.meet;

import com.google.firebase.auth.FirebaseToken;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * Per-user Google Meet connection endpoints (US-1). {@code connect}/{@code status}/{@code disconnect} are
 * user-facing (GIP-guarded); the OAuth {@code callback} is a top-level browser redirect from Google with no
 * bearer token, so it is authenticated by the signed {@code state} instead (see SecurityConfig).
 */
@RestController
@RequestMapping("/v1/integrations/meet")
public class MeetConnectionController {

    private final MeetConnectionService connectionService;
    private final MeetProperties properties;

    public MeetConnectionController(MeetConnectionService connectionService, MeetProperties properties) {
        this.connectionService = connectionService;
        this.properties = properties;
    }

    /** Returns the Google consent URL for the current user to open. */
    @GetMapping("/connect")
    public ConnectResponse connect(@AuthenticationPrincipal FirebaseToken user) {
        return new ConnectResponse(connectionService.authorizeUrl(ownerId(user)));
    }

    /** OAuth redirect target — verifies state, stores the connection, then bounces back to the UI. */
    @GetMapping("/callback")
    public ResponseEntity<Void> callback(@RequestParam String code, @RequestParam String state) {
        connectionService.handleCallback(code, state);
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(properties.postConnectRedirect()))
                .build();
    }

    @GetMapping("/status")
    public MeetConnectionStatus status(@AuthenticationPrincipal FirebaseToken user) {
        return connectionService.find(ownerId(user))
                .map(c -> new MeetConnectionStatus(true, c.getGoogleEmail(), c.getStatus()))
                .orElseGet(() -> new MeetConnectionStatus(false, null, null));
    }

    @PostMapping("/disconnect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@AuthenticationPrincipal FirebaseToken user) {
        connectionService.disconnect(ownerId(user));
    }

    private String ownerId(FirebaseToken user) {
        return user != null ? user.getUid() : "local-dev";
    }

    public record ConnectResponse(String authorizeUrl) {
    }

    public record MeetConnectionStatus(boolean connected, String email, ConnectionStatus status) {
    }
}
