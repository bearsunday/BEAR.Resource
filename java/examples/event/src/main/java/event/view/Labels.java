package event.view;

import org.springframework.stereotype.Component;

@Component
public class Labels {
    public String status(String status) {
        return switch (status) {
            case "draft" -> "下書き";
            case "published" -> "受付中";
            case "closed" -> "締切";
            case "cancelled" -> "中止";
            default -> throw new IllegalArgumentException(status);
        };
    }

    public String availability(String availability) {
        return switch (availability) {
            case "open" -> "受付中";
            case "full" -> "満席";
            case "closed" -> "締切";
            case "started" -> "始まりました";
            case "cancelled" -> "中止";
            default -> throw new IllegalArgumentException(availability);
        };
    }

    /** Why an event takes no applications. */
    public String reason(String availability) {
        return switch (availability) {
            case "full" -> "満席です";
            case "closed" -> "申込は締め切られました";
            case "started" -> "イベントは始まっています";
            case "cancelled" -> "イベントは中止になりました";
            default -> throw new IllegalArgumentException(availability);
        };
    }
}
