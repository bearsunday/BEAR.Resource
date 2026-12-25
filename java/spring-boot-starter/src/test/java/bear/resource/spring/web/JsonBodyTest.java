package bear.resource.spring.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** A JSON body is read as it comes, as the one of a {@code @RequestBody} is. */
@SpringBootTest(properties = "bear.resource.http.app=/")
@AutoConfigureMockMvc
class JsonBodyTest {
    @Autowired
    private MockMvcTester http;

    /** A body that begins with a text, and goes on with blanks to so many bytes, or breaks there. */
    private static final class Body extends ServletInputStream {
        private final byte[] start;
        private final int length;
        private final boolean breaks;
        private int read;

        Body(String start, int length, boolean breaks) {
            this.start = start.getBytes(StandardCharsets.UTF_8);
            this.length = length;
            this.breaks = breaks;
        }

        @Override
        public int read() throws IOException {
            if (read == length) {
                if (breaks) {
                    throw new IOException("The connection is gone");
                }

                return -1;
            }

            var next = read < start.length ? start[read] : ' ';
            read++;

            return next;
        }

        @Override
        public boolean isFinished() {
            return read == length;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(ReadListener listener) {
            throw new UnsupportedOperationException();
        }
    }

    private MvcTestResult post(ServletInputStream body) {
        return http.perform(context -> {
            var request = new MockHttpServletRequest(context, "POST", "/party") {
                @Override
                public ServletInputStream getInputStream() {
                    return body;
                }
            };
            request.setContentType(MediaType.APPLICATION_JSON_VALUE);

            return request;
        });
    }

    @Test
    void whatIsNoJsonIsRefusedWithoutReadingTheRest() {
        var body = new Body("no JSON", 50_000_000, false);

        assertThat(post(body)).hasStatus(400).bodyText().contains("The body is not JSON");
        assertThat(body.read).isLessThan(100_000);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 5})
    void aBodyThatBreaksOffIsNotTheFaultOfItsJson(int length) {
        assertThat(post(new Body("{\"pl", length, true))).hasStatus(400).failure().isInstanceOfSatisfying(HttpMessageNotReadableException.class,
                e -> assertThat(e.getCause()).isInstanceOf(IOException.class));
    }

    @Test
    void anEmptyBodyIsNoneAndABlankOneIsNoObject() {
        assertThat(post(new Body("", 0, false))).hasStatus(400).bodyText().contains("Bring somebody");
        assertThat(post(new Body("", 3, false))).hasStatus(400).bodyText().contains("The body is not a JSON object");
    }
}
