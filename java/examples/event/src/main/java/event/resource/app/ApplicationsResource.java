package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.ApplicationCommand;
import event.domain.ApplicationQuery;
import event.domain.EventCommand;
import event.domain.EventQuery;
import event.domain.IdGenerator;
import event.domain.Timestamp;
import event.security.ApplicationTokens;
import event.security.ApplyLimit;
import event.security.OpenToAll;
import java.time.Clock;
import java.util.Locale;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

@ResourceUri("app://self/applications")
class ApplicationsResource {
    record ApplicationRef(String applicationToken) {
    }

    private final EventQuery events;
    private final EventCommand eventCommand;
    private final ApplicationQuery applications;
    private final ApplicationCommand applicationCommand;
    private final ApplicationTokens tokens;
    private final ApplyLimit limit;
    private final IdGenerator ids;
    private final Clock clock;

    ApplicationsResource(
            EventQuery events,
            EventCommand eventCommand,
            ApplicationQuery applications,
            ApplicationCommand applicationCommand,
            ApplicationTokens tokens,
            ApplyLimit limit,
            IdGenerator ids,
            Clock clock) {
        this.events = events;
        this.eventCommand = eventCommand;
        this.applications = applications;
        this.applicationCommand = applicationCommand;
        this.tokens = tokens;
        this.limit = limit;
        this.ids = ids;
        this.clock = clock;
    }

    /** The seat is taken before the application is written, and both or neither stay. */
    @OpenToAll
    @Transactional
    @Link(rel = "goApplication", href = "app://self/application?token={applicationToken}")
    @JsonSchema(value = "applicationRef.json", params = "application_create.json")
    Resource<ApplicationRef> onPost(String eventId, String attendeeName, String email) {
        if (!limit.allows()) {
            return Problems.tooManyApplications();
        }

        var now = clock.instant();
        var found = events.item(eventId).filter(event -> !event.isDraft());
        if (found.isEmpty()) {
            return Problems.eventNotFound(eventId);
        }

        var address = email.strip().toLowerCase(Locale.ROOT);
        if (!applications.byEmail(eventId, address).isEmpty()) {
            return Problems.alreadyApplied(eventId);
        }

        if (eventCommand.take(eventId, now) == 0) {
            return events.item(eventId)
                    .map(event -> Problems.<ApplicationRef>notTakingApplications(eventId, event.availability(now)))
                    .orElseGet(() -> Problems.eventNotFound(eventId));
        }

        var applicationId = ids.next();
        try {
            applicationCommand.add(applicationId, eventId, attendeeName.strip(), address, Timestamp.of(now));
        } catch (DataAccessException e) {
            // Someone was faster with the same email; the unique index knows. The seat goes back with the transaction
            if (applications.byEmail(eventId, address).isEmpty()) {
                throw e;
            }

            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();

            return Problems.alreadyApplied(eventId);
        }

        var token = tokens.issue(applicationId, eventId, found.get().startsAt());

        return Resource.created("/application?token=" + token, new ApplicationRef(token));
    }
}
