package sales;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import sales.batch.ImportRunner;
import sales.domain.IdGenerator;
import sales.domain.ImportCommand;
import sales.domain.ImportFileCommand;
import sales.domain.ImportStatus;
import sales.domain.ImportQuery;

class StoryOnSqlTest extends AbstractStoryTest {
    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ImportRunner importRunner;

    @Autowired
    private ImportCommand command;

    @Autowired
    private ImportFileCommand fileCommand;

    @Autowired
    private ImportQuery query;

    @Autowired
    private IdGenerator generator;

    @Autowired
    private Clock now;

    /** The last row breaks the database, as a stop halfway would; nothing of the file may stay. */
    @Test
    void anImportThatFailsHalfwayLeavesNoRowsAndIsTriedAgain() {
        importRunner.run();
        var id = generator.next();
        command.add(id, "a.csv", now.instant());
        fileCommand.add(id, StoryFixtures.HEADER + "2026-12-17,H1,1,紅茶,1,500\n2026-12-17,H1,2,BROKEN,1,500\n");
        jdbc.sql("CREATE TRIGGER broken BEFORE INSERT ON sales WHEN NEW.product_name = 'BROKEN' BEGIN SELECT RAISE(ABORT, 'broken'); END").update();
        try {
            assertThat(importRunner.run()).isEmpty();
        } finally {
            jdbc.sql("DROP TRIGGER broken").update();
        }

        assertThat(jdbc.sql("SELECT COUNT(*) FROM sales WHERE import_id = ?").param(id).query(Integer.class).single()).isZero();
        assertThat(query.item(id).orElseThrow().importStatus()).isEqualTo(ImportStatus.RUNNING);

        assertThat(importRunner.run()).containsExactly(id);
        assertThat(query.item(id).orElseThrow().importedCount()).isEqualTo(2);
    }

    @Test
    void theDatabaseKeepsTheRulesOnItsOwn() {
        assertThatThrownBy(() -> jdbc.sql("UPDATE imports SET status = 'other'").update()).isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbc.sql("UPDATE sales SET quantity = 0").update()).isInstanceOf(DataAccessException.class);
    }
}
