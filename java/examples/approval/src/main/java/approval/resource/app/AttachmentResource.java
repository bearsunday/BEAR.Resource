package approval.resource.app;

import approval.domain.AttachmentQuery;
import approval.domain.CurrentUser;
import approval.domain.RequestQuery;
import approval.security.SignedIn;
import bear.resource.Download;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("app://self/attachment")
class AttachmentResource {
    private final AttachmentQuery attachments;
    private final RequestQuery requests;
    private final CurrentUser currentUser;

    AttachmentResource(AttachmentQuery attachments, RequestQuery requests, CurrentUser currentUser) {
        this.attachments = attachments;
        this.requests = requests;
        this.currentUser = currentUser;
    }

    /** Whoever may open the request may open its files. */
    @SignedIn
    Resource<Download> onGet(String attachmentId) {
        var user = currentUser.get();

        return attachments.item(attachmentId)
                .filter(file -> requests.item(file.requestId())
                        .filter(request -> request.isOpenTo(user))
                        .isPresent())
                .map(file -> Resource.ok(new Download(file.fileName(), file.mediaType(), file.content())))
                .orElseGet(() -> Problems.attachmentNotFound(attachmentId));
    }
}
