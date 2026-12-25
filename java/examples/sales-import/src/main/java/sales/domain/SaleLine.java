package sales.domain;

import java.math.BigInteger;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.regex.Pattern;

/** One row of a sales CSV that can be imported. */
public record SaleLine(Key key, String productName, int quantity, int amount) {
    private static final Pattern DATE = Pattern.compile("(\\d{4})([-/])(\\d{1,2})\\2(\\d{1,2})");
    private static final Pattern INTEGER = Pattern.compile("-?(\\d+|\\d{1,3}(,\\d{3})+)");
    private static final int MAX_QUANTITY = 99_999;
    private static final int MAX_AMOUNT = 999_999_999;

    /** What makes two rows the same sale. */
    public record Key(LocalDate saleDate, String receiptNumber, String receiptLineNumber) {
    }

    /** The row cannot be imported; the message is the reason the manager reads. */
    public static final class Unreadable extends Exception {
        private static final long serialVersionUID = 1L;

        Unreadable(String reason) {
            super(reason, null, false, false);
        }
    }

    /** Reads a row, and stops at the first thing that is wrong with it. */
    public static SaleLine parse(String text, LocalDate today) throws Unreadable {
        var fields = SalesCsv.fields(text).stream().map(String::strip).toList();
        if (fields.size() != SalesCsv.HEADER.size()) {
            throw new Unreadable("列が 6 つではありません。");
        }

        var key = new Key(
                date(fields.get(0), today), number(fields.get(1), "レシート番号"), number(fields.get(2), "明細番号"));
        var productName = notEmpty(fields.get(3), "商品名");
        if (productName.codePointCount(0, productName.length()) > 50) {
            throw new Unreadable("商品名が 50 文字を超えています。");
        }

        var quantity = integer(fields.get(4), "数量が整数ではありません。", MAX_QUANTITY, "数量が 5 桁を超えています。");
        if (quantity == 0) {
            throw new Unreadable("数量が 0 です。");
        }

        return new SaleLine(
                key,
                productName,
                quantity,
                integer(fields.get(5), "金額が円の整数ではありません。", MAX_AMOUNT, "金額が 9 桁を超えています。"));
    }

    private static LocalDate date(String text, LocalDate today) throws Unreadable {
        var matcher = DATE.matcher(text);
        if (!matcher.matches()) {
            throw new Unreadable("売上日が日付として読めません。");
        }

        LocalDate date;
        try {
            date = LocalDate.of(
                    Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(3)), Integer.parseInt(matcher.group(4)));
        } catch (DateTimeException e) {
            throw new Unreadable("売上日が日付として読めません。");
        }

        if (date.isAfter(today)) {
            throw new Unreadable("売上日が今日より先です。");
        }

        return date;
    }

    /** Excel drops the zeros in front of a number, so 0012 and 12 are the same. */
    private static String number(String text, String name) throws Unreadable {
        return notEmpty(text, name).matches("\\d+") ? text.replaceFirst("^0+(?=\\d)", "") : text;
    }

    private static String notEmpty(String text, String name) throws Unreadable {
        if (text.isEmpty()) {
            throw new Unreadable(name + "が空です。");
        }

        return text;
    }

    private static int integer(String text, String notInteger, int max, String tooLong) throws Unreadable {
        if (!INTEGER.matcher(text).matches()) {
            throw new Unreadable(notInteger);
        }

        var value = new BigInteger(text.replace(",", ""));
        if (value.abs().compareTo(BigInteger.valueOf(max)) > 0) {
            throw new Unreadable(tooLong);
        }

        return value.intValueExact();
    }
}
