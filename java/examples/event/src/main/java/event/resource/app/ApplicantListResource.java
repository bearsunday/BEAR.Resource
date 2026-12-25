package event.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.Applicant;
import event.domain.ApplicationQuery;
import event.domain.EventQuery;
import event.security.OrganizerOnly;
import java.util.List;

@ResourceUri("app://self/applicants")
class ApplicantListResource {
    record ApplicantList(String eventId, String title, List<Applicant> applicants) {
    }

    private final EventQuery events;
    private final ApplicationQuery applications;

    ApplicantListResource(EventQuery events, ApplicationQuery applications) {
        this.events = events;
        this.applications = applications;
    }

    @OrganizerOnly
    @Link(rel = "goApplicantCsv", href = "app://self/applicants-csv{?eventId}")
    @Link(rel = "goOrganizerEvent", href = "app://self/organizer-event{?eventId}")
    @JsonSchema(value = "applicantList.json", params = "event_id.json")
    Resource<ApplicantList> onGet(String eventId) {
        return events.item(eventId)
                .map(event -> Resource.ok(new ApplicantList(eventId, event.title(), applications.list(eventId))))
                .orElseGet(() -> Problems.eventNotFound(eventId));
    }
}
