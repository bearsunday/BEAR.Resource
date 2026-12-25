package lending.view;

import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

@Component
public class Labels {
    private static final Map<String, String> CATEGORIES = new LinkedHashMap<>();

    static {
        CATEGORIES.put("audio_visual", "映像・音響");
        CATEGORIES.put("event", "行事");
        CATEGORIES.put("craft", "工作・手芸");
        CATEGORIES.put("outdoor", "屋外・運動");
    }

    public Map<String, String> getCategories() {
        return CATEGORIES;
    }

    public @Nullable String category(String category) {
        return CATEGORIES.get(category);
    }

    public String availability(String availability) {
        return switch (availability) {
            case "free" -> "空いています";
            case "taken" -> "ふさがっています";
            case "broken" -> "使えません";
            default -> throw new IllegalArgumentException(availability);
        };
    }

    public String state(String state) {
        return switch (state) {
            case "reserved" -> "予約";
            case "ready" -> "受け取り待ち";
            case "lapsed" -> "流れた";
            case "lent" -> "貸出中";
            case "overdue" -> "延滞";
            case "returned" -> "返却済み";
            case "cancelled" -> "取り消し";
            default -> throw new IllegalArgumentException(state);
        };
    }

    public String obstacle(String obstacle) {
        return switch (obstacle) {
            case "broken" -> "壊れていて渡せません";
            case "not_returned" -> "前の人から返っていません";
            default -> throw new IllegalArgumentException(obstacle);
        };
    }
}
