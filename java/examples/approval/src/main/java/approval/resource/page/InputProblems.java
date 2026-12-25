package approval.resource.page;

import java.util.List;
import java.util.regex.Pattern;

/** Says in a sentence per field what is wrong with an input the app resource answered 400 to. */
final class InputProblems {
    /** The field in "/title: must be ...", "The parameter title is required" and "required property 'title' not found". */
    private static final Pattern FIELD = Pattern.compile("(?:^|, )/(\\w+)|The parameter (\\w+) |property '(\\w+)'");

    private InputProblems() {
    }

    static List<String> of(String uri, String message) {
        var found = FIELD.matcher(message).results()
                .map(match -> match.group(1) != null ? match.group(1) : match.group(2) != null ? match.group(2) : match.group(3))
                .distinct()
                .map(field -> sentence(uri, field))
                .toList();

        return found.isEmpty() ? List.of(sentence(uri, "")) : found;
    }

    private static String sentence(String uri, String field) {
        return switch (field) {
            case "title" -> "題名を入れてください（50 文字まで）";
            case "body" -> "内容を入れてください（1,000 文字まで）";
            case "amount" -> "金額を入れてください（0 円から 10 億円までの整数）";
            case "comment" -> switch (uri) {
                case "app://self/request-reject" -> "却下の理由を入れてください（500 文字まで）";
                case "app://self/request-return" -> "差し戻しの理由を入れてください（500 文字まで）";
                default -> "コメントは 500 文字までにしてください";
            };
            default -> "送られた内容が正しくありません。画面を開き直してください";
        };
    }
}
