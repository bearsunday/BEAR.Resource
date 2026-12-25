package event.resource.app;

import bear.resource.Download;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import event.domain.Applicant;
import event.domain.ApplicationQuery;
import event.domain.EventQuery;
import event.security.OrganizerOnly;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@ResourceUri("app://self/applicants-csv")
class ApplicantCsvResource {
    private static final DateTimeFormatter MINUTE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.of("Asia/Tokyo"));
    private static final String BOM = "\uFEFF";

    private final EventQuery events;
    private final ApplicationQuery applications;

    ApplicantCsvResource(EventQuery events, ApplicationQuery applications) {
        this.events = events;
        this.applications = applications;
    }

    @OrganizerOnly
    @JsonSchema(params = "event_id.json")
    Resource<Download> onGet(String eventId) {
        return events.item(eventId)
                .map(event -> Resource.ok(new Download(
                        "applicants-" + eventId + ".csv", "text/csv;charset=UTF-8",
                        csv(applications.list(eventId)).getBytes(StandardCharsets.UTF_8))))
                .orElseGet(() -> Problems.eventNotFound(eventId));
    }

    private static String csv(List<Applicant> applicants) {
        return BOM + Stream.concat(
                Stream.of(line("名前", "メールアドレス", "申し込んだ日時")),
                applicants.stream().map(applicant -> line(
                        applicant.attendeeName(), applicant.email(), MINUTE.format(Instant.parse(applicant.appliedAt())))))
                .collect(Collectors.joining());
    }

    private static String line(String... values) {
        return Stream.of(values).map(ApplicantCsvResource::quoted).collect(Collectors.joining(",", "", "\r\n"));
    }

    /** A value a spreadsheet would run as a formula starts with an apostrophe instead. */
    private static String quoted(String value) {
        var text = !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;

        return '"' + text.replace("\"", "\"\"") + '"';
    }
}
