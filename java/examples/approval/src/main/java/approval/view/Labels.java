package approval.view;

import org.springframework.stereotype.Component;

/** The words a page shows for the values of the API. */
@Component
public class Labels {
    public String status(String status) {
        return switch (status) {
            case "draft" -> "下書き";
            case "submitted" -> "判断待ち";
            case "approved" -> "承認";
            case "rejected" -> "却下";
            case "returned" -> "差し戻し";
            case "withdrawn" -> "取り下げ";
            default -> throw new IllegalArgumentException(status);
        };
    }

    /** Rounded up, so that no file is 0 KB. */
    public String kilobytes(int size) {
        return "%,d KB".formatted((size + 1023) / 1024);
    }

    public String yen(int amount) {
        return "%,d 円".formatted(amount);
    }
}
