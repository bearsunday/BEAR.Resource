package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The core works with nothing but the JDK: no framework in its classes or behind it, and no wiring to write. */
class StandaloneTest {
    enum Color { RED, BLUE }

    record Values(int count, long total, boolean open, Color color, LocalDate on, Instant at, UUID id, BigDecimal price, @Nullable Integer rest) {
    }

    @ResourceUri("app://self/values")
    static class ValuesResource {
        @Link(rel = "same", href = "app://self/values{?count,total,open,color,on,at,id,price,rest}")
        Resource<Values> onGet(Values values) {
            return Resource.ok(values);
        }
    }

    @ResourceUri("app://self/thread")
    static class ThreadResource {
        Resource<Void> onGet(Thread thread) {
            return Resource.empty();
        }
    }

    record Row(int id) {
    }

    @ResourceUri("app://self/rows")
    static class Rows {
        @Link(rel = "row", href = "app://self/row{?id}", crawl = "tree", loader = RowLoader.class)
        Resource<List<Row>> onGet() {
            return Resource.ok(List.of(new Row(1)));
        }
    }

    @ResourceUri("app://self/row")
    static class RowResource {
        Resource<Row> onGet(int id) {
            return Resource.ok(new Row(id));
        }
    }

    /** The link names the interface, and the client is given what implements it. */
    interface RowLoader extends DataLoader<Row, String> {
    }

    private static final String VALUES = "app://self/values?count=1&total=5000000000&open=true&color=blue"
            + "&on=2026-01-31&at=2026-01-31T00:00:00Z&id=00000000-0000-0000-0000-000000000001&price=9.80";

    private final ResourceClient client = ResourceClient.of(new ValuesResource(), new ThreadResource());

    @Test
    void theTypesOfTheJdkAreTakenAndALinkWritesThemBack() {
        var values = new Values(1, 5_000_000_000L, true, Color.BLUE, LocalDate.of(2026, 1, 31), Instant.parse("2026-01-31T00:00:00Z"),
                new UUID(0, 1), new BigDecimal("9.80"), null);

        assertThat(client.get(VALUES).content()).isEqualTo(values);
        assertThat(client.get(VALUES + "#link=self:same").content()).isEqualTo(values);
    }

    @Test
    void whatDoesNotFitItsTypeIsToldFieldByField() {
        assertThatThrownBy(() -> client.request(Method.GET, VALUES, Map.of("count", "", "open", "yes", "color", "green", "on", "2026-02-30")))
                .isInstanceOfSatisfying(ResourceException.class, e -> {
                    assertThat(e.code()).isEqualTo(400);
                    assertThat(e.errors()).extracting(InputError::field).containsExactly("count", "open", "color", "on");
                });
    }

    @Test
    void aTypeItDoesNotKnowIsNamed() {
        assertThatThrownBy(() -> client.get("app://self/thread?thread=1")).rootCause().hasMessageContaining("does not know java.lang.Thread");
    }

    @Test
    void theClientFindsTheLoaderOfALinkAmongTheParts() {
        RowLoader loader = keys -> Map.of(new Row(1), "loaded");

        assertThat(ResourceClient.of(new Rows(), new RowResource(), loader).get("app://self/rows#link=crawl:tree").content())
                .isEqualTo(List.of(Map.of("id", 1, "row", "loaded")));
        assertThatThrownBy(() -> ResourceClient.of(new Rows(), new RowResource()))
                .isInstanceOf(LinkException.class).hasMessageContaining("RowLoader is registered");
    }

    @Test
    void aClassCompiledWithoutTheNamesOfItsParametersIsRefused(@TempDir Path dir) throws Exception {
        var source = Files.writeString(dir.resolve("Nameless.java"), """
                @bear.resource.ResourceUri("app://self/nameless")
                class Nameless {
                    bear.resource.Resource<Void> onGet(int id) {
                        return bear.resource.Resource.empty();
                    }
                }
                """);
        var classes = Path.of(ResourceClient.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        assertThat(ToolProvider.findFirst("javac").orElseThrow().run(System.out, System.err, "-proc:none", "-cp", classes, source.toString())).isZero();

        try (var loader = new URLClassLoader(new URL[] {dir.toUri().toURL()}, ResourceClient.class.getClassLoader())) {
            var type = loader.loadClass("Nameless");
            assertThatThrownBy(() -> new ResourceRegistry().register(type, () -> type)).hasMessage("Nameless has no parameter names; compile it with javac -parameters");
        }
    }

    @Test
    void theClassesReferToNothingButTheJdkAndJspecify() throws Exception {
        var classes = Path.of(ResourceClient.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        var out = new StringWriter();
        var jdeps = ToolProvider.findFirst("jdeps").orElseThrow();
        assertThat(jdeps.run(new PrintWriter(out), new PrintWriter(out), "-verbose:package", classes.toString())).isZero();

        // The lines of a package are indented; the first one names the modules
        var packages = Pattern.compile("(?m)^\\s+\\S+\\s+-> (\\S+)").matcher(out.toString()).results().map(match -> match.group(1)).toList();
        assertThat(packages).contains("java.lang", "org.jspecify.annotations")
                .allMatch(name -> name.startsWith("java.") || name.equals("org.jspecify.annotations"));
    }

    /** Also what a dependency brings, whether or not a class refers to it. */
    @Test
    void noFrameworkIsOnTheClassPath() {
        assertThat(System.getProperty("java.class.path").replace(File.separatorChar, '/').split(File.pathSeparator))
                .anyMatch(path -> path.contains("/org/jspecify/"))
                .noneMatch(path -> path.contains("/org/springframework/") || path.contains("/jakarta/"));
    }
}
