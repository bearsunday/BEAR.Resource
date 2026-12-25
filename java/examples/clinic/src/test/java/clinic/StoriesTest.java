package clinic;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.Story;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The stories a person reads and the rows the tests follow are the same ones. */
class StoriesTest {
    @Test
    void everyStoryHasItsRow() throws IOException {
        var told = Files.readAllLines(Path.of("stories.md")).stream().filter(line -> line.startsWith("### ")).map(line -> line.substring(4)).toList();

        assertThat(Story.load("/stories.json")).extracting(Story::name).containsExactlyElementsOf(told);
    }
}
