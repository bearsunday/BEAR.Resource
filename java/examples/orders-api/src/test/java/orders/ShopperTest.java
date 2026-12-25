package orders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.URI;
import java.util.Map;
import java.util.stream.Collectors;
import orders.domain.OrderQuery;
import orders.domain.OrderStatus;
import orders.domain.SampleData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.TestPropertySource;
import shopper.Refused;
import shopper.Shopper;
import shopper.State;

/** Another program, which knows the URL of the entrance and no other, buys over HTTP. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:sqlite:target/shopper.sqlite3?foreign_keys=on&transaction_mode=IMMEDIATE&busy_timeout=5000")
class ShopperTest {
    @LocalServerPort
    private int port;

    @Autowired
    private SampleData data;

    @Autowired
    private OrderQuery orders;

    private Shopper shopper;

    @BeforeEach
    void startAgain() {
        data.reset();
        shopper = new Shopper(entrance());
    }

    private URI entrance() {
        return URI.create("http://localhost:" + port + "/");
    }

    private OrderStatus status(String orderId) {
        return orders.order(orderId).orElseThrow().status();
    }

    private void theShopSends(String orderId) {
        State.open(entrance().resolve("/shop-orders")).follow("goShopOrder", Map.of("orderId", orderId))
                .follow("doShipOrder", Map.of("trackingNumber", "JP-1"));
    }

    @Test
    void itBuysAndFinishesWhenTheParcelArrives() {
        var orderId = shopper.order("湯のみ", 2, "東京都台東区浅草 1-1");
        assertThat(status(orderId)).isEqualTo(OrderStatus.PLACED);

        shopper.goOn(orderId, Map.of("paymentToken", "tok_visa"));
        assertThat(status(orderId)).isEqualTo(OrderStatus.PAID);
        shopper.goOn(orderId, Map.of("paymentToken", "tok_visa"));
        assertThat(status(orderId)).isEqualTo(OrderStatus.PAID);

        theShopSends(orderId);
        shopper.goOn(orderId, Map.of("paymentToken", "tok_visa"));
        assertThat(status(orderId)).isEqualTo(OrderStatus.RECEIVED);
    }

    @ParameterizedTest
    @CsvSource({
        "0d000001-5b7e-4c3a-9d21-6a8e4f2b0001, doReserveStock doCancelOrder",
        "0d000002-5b7e-4c3a-9d21-6a8e4f2b0002, doCancelOrder",
        "0d000004-5b7e-4c3a-9d21-6a8e4f2b0004, doReceiveOrder",
        "0d000005-5b7e-4c3a-9d21-6a8e4f2b0005, ''",
        "0d000006-5b7e-4c3a-9d21-6a8e4f2b0006, ''",
    })
    void anOrderOffersWhatCanBeDoneWithIt(String orderId, String transitions) {
        var order = State.open(entrance()).follow("goOrder", Map.of("orderId", orderId));

        assertThat(order.body().path("_links").propertyNames().stream().filter(rel -> rel.startsWith("do")).collect(Collectors.joining(" ")))
                .isEqualTo(transitions);
    }

    /** The next step is one of the links, in every state and for both sides. */
    @ParameterizedTest
    @CsvSource({"order, 1 2 4 5 6", "shop-order, 1 2 4 5 6"})
    void theNextStepIsOffered(String path, String numbers) {
        for (var n : numbers.split(" ")) {
            var order = State.open(entrance().resolve("/%s?orderId=0d00000%s-5b7e-4c3a-9d21-6a8e4f2b000%s".formatted(path, n, n)));
            order.body().path("nextStep").asStringOpt().ifPresent(step -> assertThat(order.offers(step)).as(path + n + step).isTrue());
        }
    }

    @Test
    void aRefusedCardIsToldAndAnotherOnePays() {
        assertThatThrownBy(() -> shopper.goOn(AbstractStoryTest.PLACED, Map.of("paymentToken", "tok_declined")))
                .isInstanceOfSatisfying(Refused.class, e -> assertThat(e.code()).isEqualTo(402));

        shopper.goOn(AbstractStoryTest.PLACED, Map.of("paymentToken", "tok_visa"));
        assertThat(status(AbstractStoryTest.PLACED)).isEqualTo(OrderStatus.PAID);
    }

    @Test
    void itTellsThatThereIsNotEnough() {
        assertThatThrownBy(() -> shopper.goOn(AbstractStoryTest.TOO_MANY, Map.of("paymentToken", "tok_visa"))).hasMessageContaining("在庫が足りません");
    }
}
