package bear.mediaquery;

import static org.assertj.core.api.Assertions.assertThat;

import bear.mediaquery.app.App;
import bear.mediaquery.faked.Clocks;
import bear.mediaquery.faked.Domain;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class StartupTest {
    @Configuration
    @Import({App.class, Domain.class})
    static class Imports {
    }

    private final ApplicationContextRunner runner =
            new ApplicationContextRunner().withPropertyValues("spring.datasource.url=jdbc:sqlite::memory:");

    @Test
    void anImplementationOfTheApplicationComesFirst() {
        runner.withUserConfiguration(Imports.class)
                .withPropertyValues("bear.media-query.packages=bear.mediaquery.faked", "spring.profiles.active=fake")
                .run(context -> assertThat(context.getBean(Clocks.class).count()).isEqualTo(7));
    }

    @Test
    void withoutItTheSqlIsNeeded() {
        runner.withUserConfiguration(Imports.class)
                .withPropertyValues("bear.media-query.packages=bear.mediaquery.faked")
                .run(context -> assertThat(context).getFailure().hasMessageContaining("no sql/not_written_yet.sql"));
    }

    @Test
    void everythingThatDoesNotFitIsReportedAtOnce() {
        runner.withUserConfiguration(App.class)
                .withPropertyValues("bear.media-query.packages=bear.mediaquery.broken")
                .run(context -> assertThat(context).getFailure()
                        .hasMessageContaining("missing(): no sql/missing.sql")
                        .hasMessageContaining("typo() sql/task_item.sql: no parameter for :id")
                        .hasMessageContaining("typo() sql/task_item.sql: the SQL has no :taskId")
                        .hasMessageContaining("pages() sql/task_count.sql: Pages needs a @Pager")
                        .hasMessageContaining("plain(): it has no @DbQuery")
                        .hasMessageContaining("limited() sql/task_latest.sql: a @Pager adds its own LIMIT")
                        .hasMessageContaining("unordered() sql/task_item_unordered.sql: a @Pager needs an ORDER BY")
                        .hasMessageContaining("unordered() sql/task_item_unordered.sql: a page needs at least one row")
                        .hasMessageContaining("unread() sql/task_count.sql: nothing reads the rows of statement 1")
                        .hasMessageContaining("unreadFirst() sql/task_count_after_write.sql: nothing reads the rows of statement 1")
                        .hasMessageContaining("unreadReturning() sql/task_returning.sql: nothing reads the rows of statement 1")
                        .hasMessageContaining("wordReturning() sql/task_word_returning.sql: a write returns void or int")
                        .hasMessageContaining("unclosed() sql/task_unclosed.sql: a quote or a comment is not closed")
                        .hasMessageContaining("stream() sql/task_count.sql: Stream is neither a record nor a value")
                        .hasMessageContaining("raw() sql/task_count.sql: Object is neither a record nor a value")
                        .hasMessageContaining("listed() sql/task_count.sql: Listed.names is a List, which no column is")
                        .hasMessageContaining("otherFactory() sql/task_count.sql: TextFactory makes a String, not a Integer")
                        .hasMessageContaining("unusedFactory() sql/task_reset.sql: a write has no row for TextFactory"));
    }
}
