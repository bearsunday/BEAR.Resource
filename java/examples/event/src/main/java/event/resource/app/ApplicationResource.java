package event.resource.app;

import static bear.resource.Method.DELETE;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.ApplicationQuery;
import event.domain.Availability;
import event.security.ApplicationTokens;
import event.security.OpenToAll;
import java.time.Clock;
import java.time.Instant;

/** An application, for whoever has its link. */
@ResourceUri("app://self/application")
class ApplicationResource {
    record ApplicationBody(
            String applicationToken,
            String eventId,
            String title,
            Instant startsAt,
            Instant endsAt,
            String place,
            Availability availability,
            String attendeeName,
            String email,
            String appliedAt) {
    }

    private final ApplicationQuery applications;
    private final ApplicationTokens tokens;
    private final Clock clock;

    ApplicationResource(ApplicationQuery applications, ApplicationTokens tokens, Clock clock) {
        this.applications = applications;
        this.tokens = tokens;
        this.clock = clock;
    }

    @OpenToAll
    @Link(rel = "doCancelApplication", href = "app://self/application-cancel?token={applicationToken}", method = DELETE)
    @Link(rel = "goEvent", href = "app://self/event{?eventId}")
    @Link(rel = "goEventList", href = "app://self/events")
    @JsonSchema(value = "application.json", params = "token.json")
    Resource<ApplicationBody> onGet(String token) {
        var claim = tokens.read(token);
        if (claim.isEmpty()) {
            return Problems.linkNotUsable();
        }

        var now = clock.instant();
        if (!claim.get().expiresAt().isAfter(now)) {
            return Problems.linkExpired();
        }

        return applications.item(claim.get().applicationId())
                .map(application -> Resource.ok(new ApplicationBody(
                        token, application.eventId(), application.title(), application.startsAt(), application.endsAt(),
                        application.place(), application.availability(now), application.attendeeName(), application.email(),
                        application.appliedAt())))
                .orElseGet(Problems::applicationCancelled);
    }
}
