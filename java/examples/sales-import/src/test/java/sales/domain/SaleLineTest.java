package sales.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SaleLineTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 18);

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "2026-12-17,1,1,紅茶,1|列が 6 つではありません。",
        "2026-12-17,1,1,紅茶,1,500,|列が 6 つではありません。",
        "2026-12-17,1,1,\"紅茶,1,500|列が 6 つではありません。",
        "2026-02-29,1,1,紅茶,1,500|売上日が日付として読めません。",
        "2026-12/17,1,1,紅茶,1,500|売上日が日付として読めません。",
        "12/17/2026,1,1,紅茶,1,500|売上日が日付として読めません。",
        ",1,1,紅茶,1,500|売上日が日付として読めません。",
        "2026-12-19,1,1,紅茶,1,500|売上日が今日より先です。",
        "2026-12-17, ,1,紅茶,1,500|レシート番号が空です。",
        "2026-12-17,1,,紅茶,1,500|明細番号が空です。",
        "2026-12-17,1,1,,1,500|商品名が空です。",
        "2026-12-17,1,1,紅茶,1.5,500|数量が整数ではありません。",
        "2026-12-17,1,1,紅茶,,500|数量が整数ではありません。",
        "2026-12-17,1,1,紅茶,-0,500|数量が 0 です。",
        "2026-12-17,1,1,紅茶,100000,500|数量が 5 桁を超えています。",
        "2026-12-17,1,1,紅茶,1,500円|金額が円の整数ではありません。",
        "2026-12-17,1,1,紅茶,1,\"1,00\"|金額が円の整数ではありません。",
        "2026-12-17,1,1,紅茶,1,-1000000000|金額が 9 桁を超えています。",
        "2026-12-17,1,1,紅茶,1,99999999999999999999|金額が 9 桁を超えています。",
    })
    void aRowThatCannotBeImportedSaysWhy(String row, String reason) {
        assertThatThrownBy(() -> SaleLine.parse(row, TODAY)).hasMessage(reason);
    }

    @Test
    void theLimitsThemselvesAreFine() throws SaleLine.Unreadable {
        assertThat(SaleLine.parse("2026/1/5, 000 ,0A1," + "😀".repeat(50) + ",\"-99,999\",\"-999,999,999\"", TODAY))
                .isEqualTo(new SaleLine(
                        new SaleLine.Key(LocalDate.of(2026, 1, 5), "0", "0A1"), "😀".repeat(50), -99_999, -999_999_999));
        assertThat(SaleLine.parse("2026-12-18,1,1,紅茶,1,0", TODAY).amount()).isZero();
        assertThatThrownBy(() -> SaleLine.parse("2026-12-18,1,1," + "あ".repeat(51) + ",1,0", TODAY))
                .hasMessage("商品名が 50 文字を超えています。");
    }
}
