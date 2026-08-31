package io.lolae.api.integration.hubspot;

import io.lolae.api.crm.CrmProperties;
import io.lolae.api.identity.domain.CurrentPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/integrations/hubspot")
public class HubSpotConnectionController {

    private final HubSpotConnectionService connections;
    private final CrmProperties properties;

    public HubSpotConnectionController(HubSpotConnectionService connections, CrmProperties properties) {
        this.connections = connections;
        this.properties = properties;
    }

    @PutMapping("/connection")
    public HubSpotStatus connect(CurrentPrincipal principal, @Valid @RequestBody HubSpotConnectionRequest request) {
        connections.connect(principal.accountId(), principal.userId(), request.getAccessToken());
        return new HubSpotStatus(true, properties.summaryPropertyName());
    }

    @GetMapping("/status")
    public HubSpotStatus status(CurrentPrincipal principal) {
        boolean connected = connections.find(principal.accountId()).isPresent();
        return new HubSpotStatus(connected, properties.summaryPropertyName());
    }

    @PostMapping("/disconnect")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(CurrentPrincipal principal) {
        connections.disconnect(principal.accountId());
    }

    public record HubSpotStatus(boolean connected, String summaryProperty) {
    }
}
