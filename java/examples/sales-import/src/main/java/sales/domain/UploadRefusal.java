package sales.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

/** Why a file is not accepted. */
public enum UploadRefusal {
    @JsonProperty("noFile") NO_FILE("ファイルが選ばれていません"),
    @JsonProperty("notCsv") NOT_CSV("CSV のファイルではありません"),
    @JsonProperty("empty") EMPTY("ファイルが空です"),
    @JsonProperty("badHeader") BAD_HEADER("1 行目の見出しが違います。売上日,レシート番号,明細番号,商品名,数量,金額 の順にしてください"),
    @JsonProperty("tooLarge") TOO_LARGE("1 万行か 2MB を超えています。分けて上げてください");

    private final String message;

    UploadRefusal(String message) {
        this.message = message;
    }

    public String message() {
        return message;
    }
}
