package street.domain;

import bear.resource.Default;
import java.util.List;
import java.util.regex.Pattern;

/** The fields of the form that posts or edits a notice. No shop makes a notice to the whole street. */
public record NoticeInput(String title, String body, @Default("") List<Integer> shopIds) {
    /** The {@code \S} of json_validate as PHP reads it; to the one of Java a full-width space is a character. */
    private static final Pattern VISIBLE = Pattern.compile("\\S", Pattern.UNICODE_CHARACTER_CLASS);

    public NoticeInput {
        if (!VISIBLE.matcher(title).find() || !VISIBLE.matcher(body).find()) {
            throw new IllegalArgumentException("The title and the body need more than spaces");
        }

        shopIds = shopIds.stream().distinct().toList();
    }
}
