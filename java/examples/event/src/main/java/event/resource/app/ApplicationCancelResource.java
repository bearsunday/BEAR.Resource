package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.ApplicationCommand;
import event.domain.EventCommand;
import event.security.ApplicationTokens;
import event.security.OpenToAll;
import java.time.Clock;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/application-cancel")
class ApplicationCancelResource {
    private final ApplicationCommand applications;
    private final EventCommand events;
    private final ApplicationTokens tokens;
    private final Clock clock;

    ApplicationCancelResource(ApplicationCommand applications, EventCommand events, ApplicationTokens tokens, Clock clock) {
        this.applications = applications;
        this.events = events;
        this.tokens = tokens;
        this.clock = clock;
    }

    /** Only who deletes the row gives the seat back, so a second time frees no second seat. */
    @OpenToAll
    @Transactional
    @JsonSchema(params = "token.json")
    Resource<Void> onDelete(String token) {
        var claim = tokens.read(token);
        if (claim.isEmpty()) {
            return Problems.linkNotUsable();
        }

        if (!claim.get().expiresAt().isAfter(clock.instant())) {
            return Problems.linkExpired();
        }

        if (applications.delete(claim.get().applicationId()) == 1) {
            events.release(claim.get().eventId());
        }

        return Resource.seeOther("/event?eventId=" + claim.get().eventId());
    }
}
