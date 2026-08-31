package io.lolae.api.identity;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * The signed-in user and their active account (US-7). The UI reads this to show who is logged in and
 * which account's data it is looking at, and to label account-scoped rows with their owner. No secrets
 * are exposed — only identity and account membership.
 */
@RestController
@RequestMapping("/v1/me")
public class MeController {

    private final IdentityService identity;

    public MeController(IdentityService identity) {
        this.identity = identity;
    }

    @GetMapping
    public MeResponse me(CurrentPrincipal principal) {
        String email = identity.findUser(principal.userId()).map(User::getEmail).orElse(null);
        String displayName = identity.findUser(principal.userId()).map(User::getDisplayName).orElse(null);
        return new MeResponse(principal.userId(), principal.accountId(), principal.role(), email, displayName);
    }

    public record MeResponse(UUID userId, UUID accountId, AccountRole role, String email, String displayName) {
    }
}
