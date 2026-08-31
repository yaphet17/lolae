package io.lolae.api.identity;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Owns the identity lifecycle: maps an external Identity Platform uid to an internal {@link User},
 * provisioning one just-in-time on first login together with a personal {@link Account} the user owns and
 * is a member of. This guarantees every authenticated caller resolves to a {@link CurrentPrincipal} with
 * an account to scope their data to — the invariant the rest of the app relies on.
 */
@Service
public class IdentityService {

    private final UserRepository users;
    private final AccountRepository accounts;
    private final AccountMemberRepository members;

    public IdentityService(UserRepository users, AccountRepository accounts, AccountMemberRepository members) {
        this.users = users;
        this.accounts = accounts;
        this.members = members;
    }

    /**
     * Resolves the caller identified by {@code authProviderId} to a {@link CurrentPrincipal}, provisioning
     * the user + personal account on first sight. {@code email}/{@code displayName} seed a new user's
     * profile (and back-fill a blank one) but never overwrite an existing value.
     */
    @Transactional
    public CurrentPrincipal resolve(String authProviderId, String email, String displayName) {
        User user = users.findByAuthProviderId(authProviderId)
                .map(existing -> backfillProfile(existing, email, displayName))
                .orElseGet(() -> provision(authProviderId, email, displayName));

        UUID accountId = user.getDefaultAccountId();
        AccountRole role = members.findByAccountIdAndUserId(accountId, user.getId())
                .map(AccountMember::getRole)
                .orElse(AccountRole.OWNER);
        return new CurrentPrincipal(user.getId(), accountId, authProviderId, role);
    }

    private User provision(String authProviderId, String email, String displayName) {
        try {
            User user = users.save(new User()
                    .setAuthProviderId(authProviderId)
                    .setEmail(email)
                    .setDisplayName(displayName));

            Account account = accounts.save(new Account()
                    .setName(personalAccountName(email, displayName))
                    .setOwnerUserId(user.getId()));

            members.save(new AccountMember()
                    .setAccountId(account.getId())
                    .setUserId(user.getId())
                    .setRole(AccountRole.OWNER));

            return users.save(user.setDefaultAccountId(account.getId()));
        } catch (DataIntegrityViolationException raced) {
            // A concurrent first request won the unique auth_provider_id; use the row it created.
            return users.findByAuthProviderId(authProviderId).orElseThrow(() -> raced);
        }
    }

    private User backfillProfile(User user, String email, String displayName) {
        boolean changed = false;
        if (isBlank(user.getEmail()) && !isBlank(email)) {
            user.setEmail(email);
            changed = true;
        }
        if (isBlank(user.getDisplayName()) && !isBlank(displayName)) {
            user.setDisplayName(displayName);
            changed = true;
        }
        return changed ? users.save(user) : user;
    }

    private String personalAccountName(String email, String displayName) {
        if (!isBlank(displayName)) {
            return displayName + "'s account";
        }
        if (!isBlank(email)) {
            return email;
        }
        return "Personal account";
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public Optional<User> findUser(UUID userId) {
        return users.findById(userId);
    }

    /** Display label for one user id (see {@link #displayNames}); null for a null or unknown id. */
    @Transactional(readOnly = true)
    public String displayName(UUID userId) {
        return userId == null ? null : users.findById(userId).map(IdentityService::displayLabel).orElse(null);
    }

    /**
     * Display labels for a set of user ids, for surfacing "whose prospect/run this is" in the UI. Prefers
     * the display name, falls back to email; ids with no user (or null ids) are simply absent from the map.
     */
    @Transactional(readOnly = true)
    public Map<UUID, String> displayNames(Collection<UUID> userIds) {
        Map<UUID, String> names = new HashMap<>();
        for (User user : users.findByIdIn(userIds.stream().filter(id -> id != null).toList())) {
            names.put(user.getId(), displayLabel(user));
        }
        return names;
    }

    private static String displayLabel(User user) {
        if (!isBlank(user.getDisplayName())) {
            return user.getDisplayName();
        }
        return isBlank(user.getEmail()) ? null : user.getEmail();
    }
}
