package clinic.view;

import org.springframework.stereotype.Component;

@Component
public class Labels {
    public String status(String status) {
        return switch (status) {
            case "booked" -> "予約";
            case "arrived" -> "来院";
            case "finished" -> "終了";
            case "cancelled" -> "取消";
            default -> throw new IllegalArgumentException(status);
        };
    }
}
