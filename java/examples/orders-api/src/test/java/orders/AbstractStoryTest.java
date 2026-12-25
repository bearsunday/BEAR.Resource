package orders;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import bear.resource.story.Story;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import orders.domain.ProductQuery;
import orders.domain.SampleData;
import orders.domain.SandboxPayments;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The stories and their rules, by following the links of the app resources. */
@SpringBootTest
abstract class AbstractStoryTest {
    static final String CART = "c0000001-7a4e-4b52-8f1d-3c5a9e200001";
    static final String PLACED = "0d000001-5b7e-4c3a-9d21-6a8e4f2b0001";
    static final String PAID = "0d000002-5b7e-4c3a-9d21-6a8e4f2b0002";
    static final String SHIPPED = "0d000004-5b7e-4c3a-9d21-6a8e4f2b0004";
    static final String CANCELLED = "0d000006-5b7e-4c3a-9d21-6a8e4f2b0006";
    static final String TOO_MANY = "0d000007-5b7e-4c3a-9d21-6a8e4f2b0007";

    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    @Autowired
    private SampleData data;

    @Autowired
    private ProductQuery products;

    @Autowired
    SandboxPayments payments;

    ResourceClient client;

    static List<Story> stories() {
        return Story.load("/kata/stories.json");
    }

    @BeforeEach
    void startAgain() {
        data.reset();
        client = new ResourceClient(registry, options.declared(ResourceObserver.NONE));
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var end = client.get(story.uri());

        assertThat(end.code()).as("code").isEqualTo(story.code());
        assertThat(end.uri().path()).as("path").isEqualTo(story.path());
        story.body().forEach((path, expected) -> assertThat(value(end, path)).as(path).isEqualTo(String.valueOf(expected)));
    }

    /** "products.0.name" and, for how many there are, "products.#". */
    static String value(Response response, String path) {
        JsonNode node = JsonMapper.shared().valueToTree(response.content());
        for (var name : path.split("\\.")) {
            if (name.equals("#")) {
                return String.valueOf(node.size());
            }

            node = name.matches("\\d+") ? node.path(Integer.parseInt(name)) : node.path(name);
        }

        assertThat(node.isMissingNode()).as(path + " is there").isFalse();

        return node.isNull() ? "null" : node.asString();
    }

    int stock(String productId) {
        return products.product(productId).orElseThrow().stock();
    }

    Response put(String path, String orderId) {
        return client.request(Method.PUT, "app://self/" + path, Map.of("orderId", orderId));
    }

    Response pay(String orderId, String token) {
        return client.request(Method.PUT, "app://self/order-payment", Map.of("orderId", orderId, "paymentToken", token));
    }

    @Test
    void payingTakesTheStockAndTheMoneyOnce() {
        assertThat(put("order-reservation", PLACED).code()).isEqualTo(303);
        assertThat(put("order-reservation", PLACED).code()).isEqualTo(303);
        assertThat(pay(PLACED, "tok_visa").code()).isEqualTo(303);
        assertThat(pay(PLACED, "tok_visa").code()).isEqualTo(303);

        assertThat(stock("cup")).isEqualTo(3);
        assertThat(stock("tea")).isEqualTo(19);
        assertThat(payments.held(PLACED)).isEqualTo(6000);
    }

    @Test
    void aRefusedPaymentTakesNothing() {
        put("order-reservation", PLACED);
        assertThat(pay(PLACED, "tok_declined").code()).isEqualTo(402);
        assertThat(put("order-reservation", TOO_MANY).code()).isEqualTo(409);
        assertThat(pay(TOO_MANY, "tok_visa").code()).isEqualTo(409);

        assertThat(stock("cup")).as("still put aside").isEqualTo(3);
        assertThat(stock("pot")).isEqualTo(1);
        assertThat(payments.held(PLACED) + payments.held(TOO_MANY)).isZero();
        assertThat(pay(PLACED, "tok_visa").code()).isEqualTo(303);
    }

    @Test
    void cancellingGivesTheMoneyAndTheStockBackOnce() {
        assertThat(put("order-cancel", PAID).code()).isEqualTo(303);
        assertThat(put("order-cancel", PAID).code()).isEqualTo(303);

        assertThat(payments.held(PAID)).isZero();
        assertThat(stock("tea")).isEqualTo(23);
        put("order-cancel", PLACED);
        assertThat(stock("tea")).as("nothing was taken for it").isEqualTo(23);
    }

    @Test
    void aRefundGivesTheMoneyBackAndNoStock() {
        assertThat(put("shop-order-refund", SHIPPED).code()).isEqualTo(303);

        assertThat(payments.held(SHIPPED)).isZero();
        assertThat(stock("pot")).isEqualTo(1);
    }

    /** The link is not there any more, and who sends the request all the same is refused. */
    @Test
    void whatTheStateDoesNotAllowIsNeitherOfferedNorDone() {
        assertThat(client.get("app://self/order?orderId=" + SHIPPED).resource().withheld()).contains("doCancelOrder");
        refused(put("order-cancel", SHIPPED), "この注文は、今の状態ではやめられません", "shipped");
        assertThat(client.get("app://self/order?orderId=" + CANCELLED).resource().withheld()).contains("doPayOrder");
        refused(pay(CANCELLED, "tok_visa"), "この注文は、今の状態では払えません", "cancelled");
        refused(put("order-receipt", PAID), "この注文は、今の状態では受け取れません", "paid");
        assertThat(client.get("app://self/shop-order?orderId=" + PLACED).resource().withheld()).contains("doShipOrder");
        refused(client.request(Method.PUT, "app://self/shop-order-shipment", Map.of("orderId", PLACED, "trackingNumber", "x")),
                "この注文は、今の状態では送れません", "placed");
        assertThat(client.get("app://self/shop-order?orderId=" + PAID).resource().withheld()).contains("doRefundOrder");
        refused(put("shop-order-refund", PAID), "この注文は、今の状態では返金できません", "paid");
    }

    private static void refused(Response response, String message, String status) {
        assertThat(response.code()).isEqualTo(409);
        assertThat(value(response, "message")).isEqualTo(message);
        assertThat(value(response, "status")).isEqualTo(status);
    }

    @Test
    void oneCartIsOneOrder() {
        var order = Map.of("cartId", CART, "address", "x");
        var first = client.request(Method.POST, "app://self/orders", order);
        var second = client.request(Method.POST, "app://self/orders", order);

        assertThat(first.code()).isEqualTo(201);
        assertThat(second.code()).isEqualTo(303);
        assertThat(second.resource().location()).isEqualTo(first.resource().location());
        assertThat(client.request(Method.POST, "app://self/cart-items", Map.of("cartId", CART, "productId", "tea", "quantity", 1)).code())
                .isEqualTo(409);
        assertThat(client.request(Method.DELETE, "app://self/cart-items", Map.of("cartId", CART, "productId", "tea")).code()).isEqualTo(409);
    }

    @ParameterizedTest
    @CsvSource({"0, 400", "100, 400", "97, 303", "98, 409"})
    void upToNinetyNine(int quantity, int code) {
        assertThat(codeOf(() -> client.request(Method.POST, "app://self/cart-items",
                Map.of("cartId", CART, "productId", "tea", "quantity", quantity)))).isEqualTo(code);
    }

    @ParameterizedTest
    @CsvSource({"order", "shop-order"})
    void anUnknownOrderIsNotFound(String path) {
        assertThat(client.get("app://self/" + path + "?orderId=none").code()).isEqualTo(404);
        for (var change : List.of("order-cancel", "order-receipt", "shop-order-refund")) {
            assertThat(put(change, "none").code()).isEqualTo(404);
        }
    }

    static int codeOf(Supplier<Response> request) {
        try {
            return request.get().code();
        } catch (ResourceException e) {
            return e.code();
        }
    }
}
