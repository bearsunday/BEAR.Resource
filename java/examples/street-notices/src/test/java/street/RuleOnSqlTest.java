package street;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Method;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;

/** The same rules on SQL, and what the rows have to be: the rest of tests/Story/PersistedStoryTest.php. */
class RuleOnSqlTest extends AbstractRuleTest {
    @Autowired
    private JdbcClient jdbc;

    private int count(String table) {
        return jdbc.sql("SELECT COUNT(*) FROM " + table).query(Integer.class).single();
    }

    private void delete() {
        assertThat(client.request(Method.DELETE, "app://self/notice-delete", Map.of("noticeId", YEAR_END)).code()).isEqualTo(303);
    }

    @Test
    void deletingANoticeDeletesItsLinksToShopsAndNothingElse() {
        delete();

        assertThat(count("notice_shops WHERE notice_id = '" + YEAR_END + "'")).isZero();
        assertThat(List.of(count("notices"), count("notice_shops"), count("shops"))).containsExactly(31, 32, 8);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    void editingANoticeGoneByTheTimeOfTheWriteWritesNothing(int shops) {
        delete();
        var before = List.of(count("notices"), count("notice_shops"));

        var input = shops == 0 ? edit(YEAR_END, "年末年始の営業", "本文") : edit(YEAR_END, "年末年始の営業", "本文", 1);
        assertThat(client.request(Method.PUT, "app://self/notice-edit", input).code()).isEqualTo(404);
        assertThat(List.of(count("notices"), count("notice_shops"))).isEqualTo(before);
    }

    @Test
    void editingOneNoticeLeavesTheOthers() {
        var others = "notices WHERE title = '題名'";
        client.request(Method.PUT, "app://self/notice-edit", edit(YEAR_END, "題名", "本文", 4));

        assertThat(count(others)).isEqualTo(1);
        assertThat(count("notice_shops")).isEqualTo(33);
    }

    @Test
    void theDatabaseRefusesALinkToAShopThatDoesNotExist() {
        assertThatThrownBy(() -> jdbc.sql("INSERT INTO notice_shops (notice_id, shop_id) VALUES (?, 99)").param(YEAR_END).update())
                .isInstanceOf(DataAccessException.class);
    }
}
