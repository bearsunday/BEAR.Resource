package event.resource.page;

import java.util.List;
import java.util.regex.Pattern;

/** Says in a sentence per field what is wrong with an input the app resource answered 400 to. */
final class InputProblems {
    /** The field in "/title: must be ...", "The parameter title is required" and "required property 'title' not found". */
    private static final Pattern FIELD = Pattern.compile("(?:^|, )/(\\w+)|The parameter (\\w+) |property '(\\w+)'");

    private InputProblems() {
    }

    static List<String> of(String message) {
        var found = FIELD.matcher(message).results()
                .map(match -> match.group(1) != null ? match.group(1) : match.group(2) != null ? match.group(2) : match.group(3))
                .distinct()
                .map(InputProblems::sentence)
                .distinct()
                .toList();

        return found.isEmpty() ? List.of(sentence("")) : found;
    }

    private static String sentence(String field) {
        return switch (field) {
            case "attendeeName" -> "名前を入れてください（50 文字まで）";
            case "email" -> "メールアドレスを正しい形で入れてください";
            case "title" -> "題名を入れてください（60 文字まで）";
            case "startsAt" -> "始まる日時を入れてください";
            case "endsAt" -> "終わる日時を入れてください";
            case "place" -> "場所を入れてください（100 文字まで）";
            case "capacity" -> "定員を 1 から 500 までの数で入れてください";
            case "description" -> "説明を入れてください（4,000 文字まで）";
            default -> "送られた内容が正しくありません。画面を開き直してください";
        };
    }
}
