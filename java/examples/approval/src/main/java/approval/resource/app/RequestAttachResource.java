package approval.resource.app;

import approval.domain.AttachmentCommand;
import approval.domain.AttachmentQuery;
import approval.domain.CurrentUser;
import approval.domain.IdGenerator;
import approval.domain.RequestQuery;
import approval.domain.RequestStatus;
import approval.security.SignedIn;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.annotation.Transactional;

@ResourceUri("app://self/request-attach")
class RequestAttachResource {
    private static final int MAX_FILES = 5;
    private static final int MAX_SIZE = 10 * 1024 * 1024;
    private static final int MAX_NAME = 255;

    /** How a file of each type begins. The type itself is only what the sender says. */
    private static final Map<String, byte[]> BEGINNINGS = Map.of(
            "application/pdf", new byte[] {'%', 'P', 'D', 'F', '-'},
            "image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'},
            "image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

    private final RequestQuery requests;
    private final AttachmentQuery attachments;
    private final AttachmentCommand command;
    private final CurrentUser currentUser;
    private final IdGenerator ids;

    RequestAttachResource(
            RequestQuery requests, AttachmentQuery attachments, AttachmentCommand command, CurrentUser currentUser, IdGenerator ids) {
        this.requests = requests;
        this.attachments = attachments;
        this.command = command;
        this.currentUser = currentUser;
        this.ids = ids;
    }

    /** In one transaction, so that neither the state nor the number of files changes between the look and the insert. */
    @SignedIn
    @Transactional
    Resource<Void> onPost(String requestId, @Nullable UploadedFile attachment) {
        var found = requests.item(requestId).filter(request -> request.isOf(currentUser.get()));
        if (found.isEmpty()) {
            return Problems.requestNotFound(requestId);
        }

        var status = found.get().status();
        if (status != RequestStatus.DRAFT && status != RequestStatus.RETURNED) {
            return Problems.notInThisState(found.get(), "資料を添えられません");
        }

        if (attachment == null || attachment.content().length == 0) {
            return Problems.badFile("添える資料を選んでください");
        }

        if (attachment.content().length > MAX_SIZE) {
            return Problems.badFile("資料は 1 つ 10MB までです");
        }

        var mediaType = attachment.mediaType().split(";")[0].strip().toLowerCase(Locale.ROOT);
        if (!isOfType(mediaType, attachment.content())) {
            return Problems.badFile("添えられる資料は PDF と画像（PNG・JPEG）だけです");
        }

        var fileName = attachment.fileName().substring(
                Math.max(attachment.fileName().lastIndexOf('/'), attachment.fileName().lastIndexOf('\\')) + 1);
        if (fileName.isBlank() || fileName.length() > MAX_NAME) {
            return Problems.badFile("資料のファイル名は 255 文字までにしてください");
        }

        if (attachments.list(requestId).size() >= MAX_FILES) {
            return Problems.attachmentsAreFull(requestId);
        }

        command.add(ids.next(), requestId, fileName, mediaType, attachment.content().length, attachment.content());

        return Resource.seeOther("/request?requestId=" + requestId);
    }

    private static boolean isOfType(String mediaType, byte[] content) {
        var beginning = BEGINNINGS.get(mediaType);

        return beginning != null
                && content.length >= beginning.length
                && Arrays.equals(content, 0, beginning.length, beginning, 0, beginning.length);
    }
}
