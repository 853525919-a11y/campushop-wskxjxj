package campusshop;

import campusshop.web.ShopStore;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
class OrderApiTest {

    private static final String ALICE_ADDRESS = "学生公寓 3 栋 402";
    private static final String ALICE_PHONE = "13800000001";
    private static final String BOB_ADDRESS = "学生公寓 5 栋 117";
    private static final String BOB_PHONE = "13800000002";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ShopStore store;

    @BeforeEach
    void resetStore() {
        store.reset();
    }

    private String loginAs(String username, String password) throws Exception {
        String requestBody = """
                {"username":"%s","password":"%s"}
                """.formatted(username, password);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode json = readJson(result);
        String token = json.path("token").asText();
        assertThat(token).isNotBlank();
        return token;
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private JsonNode readJson(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private BigDecimal amount(JsonNode node, String field) {
        return new BigDecimal(node.path(field).asText());
    }

    @Test
    void createOrder_existingProduct_returns201WithBodyAndStockSideEffect() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":2}
                                """))
                .andReturn();

        int status = result.getResponse().getStatus();
        JsonNode json = readJson(result);
        // 计算过程：笔记本 50.00 × 2 = 100.00；满 100.00 减 10.00，应付 90.00
        BigDecimal expectedTotal = new BigDecimal("90.00");

        assertThat(status).isEqualTo(201);
        assertThat(json.path("id").asInt()).isPositive();
        assertThat(json.path("user").asText()).isEqualTo("alice");
        assertThat(json.path("items")).hasSize(1);
        assertThat(json.path("items").get(0).path("productId").asText()).isEqualTo("p1");
        assertThat(json.path("items").get(0).path("quantity").asInt()).isEqualTo(2);
        assertThat(amount(json, "total")).isEqualByComparingTo(expectedTotal);
        assertThat(json.path("address").asText()).isEqualTo(ALICE_ADDRESS);
        assertThat(json.path("phone").asText()).isEqualTo(ALICE_PHONE);

        int createdOrderId = json.path("id").asInt();
        assertThat(store.getStock("p1")).isEqualTo(98);
        assertThat(store.ordersOf("alice")).hasSize(2);
        assertThat(store.findOrder(createdOrderId)).isNotNull();
        assertThat(store.findOrder(createdOrderId).user()).isEqualTo("alice");
    }

    @Test
    void createOrder_maxQuantity99_returns201WithExpectedTotal() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p2","quantity":99}
                                """))
                .andReturn();

        int status = result.getResponse().getStatus();
        JsonNode json = readJson(result);
        // 计算过程：中性笔 2.50 × 99 = 247.50；满 100.00 减 10.00，应付 237.50
        BigDecimal expectedTotal = new BigDecimal("237.50");

        assertThat(status).isEqualTo(201);
        assertThat(json.path("items").get(0).path("quantity").asInt()).isEqualTo(99);
        assertThat(amount(json, "total")).isEqualByComparingTo(expectedTotal);
        assertThat(store.getStock("p2")).isEqualTo(401);
    }

    @Test
    void createOrder_missingProductId_returns400() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity":1}
                                """))
                .andReturn();

        int status = result.getResponse().getStatus();
        assertSoftly(softly -> {
            softly.assertThat(status)
                    .as("缺少必填 productId 应返回 400")
                    .isEqualTo(400);
            softly.assertThat(store.getStock("p1"))
                    .as("缺少参数不得改变库存")
                    .isEqualTo(100);
            softly.assertThat(store.ordersOf("alice"))
                    .as("缺少参数不得创建订单")
                    .hasSize(1);
        });
    }

    @ParameterizedTest(name = "缺少数量或空请求体：{0}")
    @ValueSource(strings = {
            "{\"productId\":\"p1\"}",
            "{}"
    })
    void createOrder_missingQuantityOrEmptyBody_returns400(String requestBody) throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(store.getStock("p1")).isEqualTo(100);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void createOrder_quantityZero_returns400WithoutSideEffects() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":0}
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(store.getStock("p1")).isEqualTo(100);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void createOrder_quantityNegative_returns400WithoutSideEffects() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":-1}
                                """))
                .andReturn();

        int status = result.getResponse().getStatus();
        assertSoftly(softly -> {
            softly.assertThat(status)
                    .as("需求 4.6：购买数量必须在 1～99，quantity=-1 应返回 400")
                    .isEqualTo(400);
            softly.assertThat(store.getStock("p1"))
                    .as("非法数量不得改变库存")
                    .isEqualTo(100);
            softly.assertThat(store.ordersOf("alice"))
                    .as("非法数量不得创建订单")
                    .hasSize(1);
        });
    }

    @Test
    void createOrder_quantity100_returns400WithoutSideEffects() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":100}
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(store.getStock("p1")).isEqualTo(100);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @ParameterizedTest(name = "非法数量类型：{0}")
    @ValueSource(strings = {
            "{\"productId\":\"p1\",\"quantity\":1.5}",
            "{\"productId\":\"p1\",\"quantity\":\"abc\"}"
    })
    void createOrder_invalidQuantityType_returns400(String requestBody) throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(store.getStock("p1")).isEqualTo(100);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void createOrder_withoutAuthorization_returns401WithoutSideEffects() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":1}
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("p1")
                .doesNotContain("alice");
        assertThat(store.getStock("p1")).isEqualTo(100);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @ParameterizedTest(name = "认证头非法：{0}")
    @ValueSource(strings = {"Basic abc", "Bearer invalid-token", "Bearer"})
    void createOrder_invalidOrMalformedAuthorization_returns401(String authorization) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", authorization)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":1}
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(store.getStock("p1")).isEqualTo(100);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void createOrder_extraUserFields_isIgnoredAndOrderBelongsToCurrentUser() throws Exception {
        String bobToken = loginAs("bob", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(bobToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":1,"userId":"alice","user":"alice"}
                                """))
                .andReturn();

        int status = result.getResponse().getStatus();
        assertThat(status).isIn(201, 400);
        if (status == 201) {
            JsonNode json = readJson(result);
            assertThat(json.path("user").asText()).isEqualTo("bob");
            assertThat(store.getStock("p1")).isEqualTo(99);
            assertThat(store.ordersOf("bob")).hasSize(2);
            assertThat(store.ordersOf("alice")).hasSize(1);
            assertThat(store.ordersOf("alice"))
                    .allMatch(order -> order.user().equals("alice"));
        } else {
            assertThat(store.getStock("p1")).isEqualTo(100);
            assertThat(store.ordersOf("bob")).hasSize(1);
            assertThat(store.ordersOf("alice")).hasSize(1);
        }
    }

    @Test
    void createOrder_productNotFound_returns404WithoutSideEffects() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p999","quantity":1}
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
        JsonNode json = readJson(result);
        assertThat(json.path("error").asText()).isEqualTo("商品不存在");
        assertThat(store.getStock("p999")).isZero();
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void createOrder_outOfStock_returns409WithoutDeductingOrCreatingOrder() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p6","quantity":1}
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        JsonNode json = readJson(result);
        assertThat(json.path("error").asText()).isEqualTo("库存不足");
        assertThat(store.getStock("p6")).isZero();
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void createOrder_quantityExceedsStock_returns409WithoutDeductingOrCreatingOrder() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p5","quantity":11}
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(409);
        JsonNode json = readJson(result);
        assertThat(json.path("error").asText()).isEqualTo("库存不足");
        assertThat(store.getStock("p5")).isEqualTo(10);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void createOrder_paymentFailed_returns402AndRestoresStock() throws Exception {
        // 测试夹具：新增高价商品并补足库存；不改动既有商品和业务代码
        store.getProducts().add(new Product("p-high-6000", "高价测试商品", new BigDecimal("6000.00")));
        store.restore("p-high-6000", 3);
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p-high-6000","quantity":1}
                                """))
                .andReturn();

        // 计算过程：6000.00 × 1 = 6000.00；满 100.00 减 10.00，应付 5990.00 > 5000.00
        // FakePaymentGateway 返回 false，触发支付失败
        assertThat(result.getResponse().getStatus()).isEqualTo(402);
        JsonNode json = readJson(result);
        assertThat(json.path("error").asText()).isEqualTo("支付失败");
        assertThat(store.getStock("p-high-6000")).isEqualTo(3);
        assertThat(store.ordersOf("alice")).hasSize(1);
    }

    @Test
    void getOrders_alice_returnsOnlyOwnOrders() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(get("/api/orders")
                        .header("Authorization", bearer(token)))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode json = readJson(result);
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        // 预置订单 1001：笔记本 50.00 × 2 = 100.00；满减 10.00 后为 90.00
        BigDecimal expectedTotal = new BigDecimal("90.00");

        assertThat(json.isArray()).isTrue();
        assertThat(json).hasSize(1);
        assertThat(json.get(0).path("id").asInt()).isEqualTo(1001);
        assertThat(json.get(0).path("user").asText()).isEqualTo("alice");
        assertThat(json.get(0).path("items")).hasSize(1);
        assertThat(json.get(0).path("items").get(0).path("productId").asText()).isEqualTo("p1");
        assertThat(json.get(0).path("items").get(0).path("quantity").asInt()).isEqualTo(2);
        assertThat(amount(json.get(0), "total")).isEqualByComparingTo(expectedTotal);
        assertThat(json.get(0).path("address").asText()).isEqualTo(ALICE_ADDRESS);
        assertThat(json.get(0).path("phone").asText()).isEqualTo(ALICE_PHONE);
        assertThat(body)
                .doesNotContain("1002")
                .doesNotContain("bob")
                .doesNotContain(BOB_ADDRESS)
                .doesNotContain(BOB_PHONE);
        assertThat(store.getStock("p1")).isEqualTo(100);
    }

    @Test
    void getOrders_missingAuthorization_returns401() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/orders"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("1001")
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(ALICE_PHONE);
    }

    @ParameterizedTest(name = "GET /api/orders 非法认证头：{0}")
    @ValueSource(strings = {"Basic abc", "Bearer invalid-token", "Bearer"})
    void getOrders_invalidOrMalformedAuthorization_returns401(String authorization) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/orders")
                        .header("Authorization", authorization))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("1001")
                .doesNotContain("1002")
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(BOB_ADDRESS);
    }

    @Test
    void getOrders_withAliceQueryParameterAsBob_returnsOnlyBobOrders() throws Exception {
        String token = loginAs("bob", "123456");

        MvcResult result = mockMvc.perform(get("/api/orders")
                        .param("user", "alice")
                        .header("Authorization", bearer(token)))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode json = readJson(result);
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        // 预置订单 1002：双肩包 129.00 × 1 = 129.00；满减 10.00 后为 119.00
        BigDecimal expectedTotal = new BigDecimal("119.00");

        assertThat(json.isArray()).isTrue();
        assertThat(json).hasSize(1);
        assertThat(json.get(0).path("id").asInt()).isEqualTo(1002);
        assertThat(json.get(0).path("user").asText()).isEqualTo("bob");
        assertThat(amount(json.get(0), "total")).isEqualByComparingTo(expectedTotal);
        assertThat(body)
                .doesNotContain("1001")
                .doesNotContain("alice")
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(ALICE_PHONE);
        assertThat(store.getStock("p1")).isEqualTo(100);
    }

    @Test
    void getOrders_carolHasNoOrders_returnsEmptyArray() throws Exception {
        String token = loginAs("carol", "123456");

        MvcResult result = mockMvc.perform(get("/api/orders")
                        .header("Authorization", bearer(token)))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode json = readJson(result);
        assertThat(json.isArray()).isTrue();
        assertThat(json).isEmpty();
        assertThat(store.getStock("p1")).isEqualTo(100);
    }

    @Test
    void getOrderById_aliceOwnOrder_returns200WithDetails() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(get("/api/orders/1001")
                        .header("Authorization", bearer(token)))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        JsonNode json = readJson(result);
        // 预置订单 1001：笔记本 50.00 × 2 = 100.00；满减 10.00 后为 90.00
        BigDecimal expectedTotal = new BigDecimal("90.00");

        assertThat(json.path("id").asInt()).isEqualTo(1001);
        assertThat(json.path("user").asText()).isEqualTo("alice");
        assertThat(json.path("items")).hasSize(1);
        assertThat(json.path("items").get(0).path("productId").asText()).isEqualTo("p1");
        assertThat(json.path("items").get(0).path("quantity").asInt()).isEqualTo(2);
        assertThat(amount(json, "total")).isEqualByComparingTo(expectedTotal);
        assertThat(json.path("address").asText()).isEqualTo(ALICE_ADDRESS);
        assertThat(json.path("phone").asText()).isEqualTo(ALICE_PHONE);
        assertThat(json.path("createdAt").asText()).isNotBlank();
        assertThat(store.getStock("p1")).isEqualTo(100);
    }

    @Test
    void getOrderById_missingId_returns400Or404() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(get("/api/orders/")
                        .header("Authorization", bearer(token)))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isIn(400, 404);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(ALICE_PHONE)
                .doesNotContain(BOB_ADDRESS)
                .doesNotContain(BOB_PHONE);
    }

    @ParameterizedTest(name = "非法订单 id：{0}")
    @ValueSource(strings = {"abc", "999999999999999999999"})
    void getOrderById_nonNumericOrOutOfRangeId_returns400(String id) throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(get("/api/orders/{id}", id)
                        .header("Authorization", bearer(token)))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(ALICE_PHONE)
                .doesNotContain(BOB_ADDRESS)
                .doesNotContain(BOB_PHONE);
    }

    @Test
    void getOrderById_withoutAuthorization_returns401() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/orders/1001"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("1001")
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(ALICE_PHONE);
    }

    @ParameterizedTest(name = "GET /api/orders/1001 非法认证头：{0}")
    @ValueSource(strings = {"Basic abc", "Bearer invalid-token", "Bearer"})
    void getOrderById_invalidOrMalformedAuthorization_returns401(String authorization) throws Exception {
        MvcResult result = mockMvc.perform(get("/api/orders/1001")
                        .header("Authorization", authorization))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(401);
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(ALICE_PHONE)
                .doesNotContain(BOB_ADDRESS)
                .doesNotContain(BOB_PHONE);
    }

    /**
     * 缺陷 7：越权访问泄露他人订单信息
     */
    @Test
    void getOrderById_otherUsersOrder_returns403Or404AndDoesNotLeakBobData() throws Exception {
        String bobToken = loginAs("bob", "123456");
        MvcResult createResult = mockMvc.perform(post("/api/orders")
                        .header("Authorization", bearer(bobToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"productId":"p1","quantity":1}
                                """))
                .andReturn();

        assertThat(createResult.getResponse().getStatus()).isEqualTo(201);
        JsonNode createdOrder = readJson(createResult);
        assertThat(createdOrder.path("user").asText()).isEqualTo("bob");
        int bobOrderId = createdOrder.path("id").asInt();
        assertThat(bobOrderId).isPositive();

        String aliceToken = loginAs("alice", "123456");
        MvcResult result = mockMvc.perform(get("/api/orders/{id}", bobOrderId)
                        .header("Authorization", bearer(aliceToken)))
                .andReturn();

        int status = result.getResponse().getStatus();
        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertSoftly(softly -> {
            softly.assertThat(status)
                    .as("需求 4.7：查看他人订单应返回 403 或 404")
                    .isIn(403, 404);
            softly.assertThat(body)
                    .as("不得泄露 bob 的地址")
                    .doesNotContain(BOB_ADDRESS);
            softly.assertThat(body)
                    .as("不得泄露 bob 的电话")
                    .doesNotContain(BOB_PHONE);
            softly.assertThat(body)
                    .as("不得泄露 bob 的订单明细")
                    .doesNotContain("\"items\"")
                    .doesNotContain("\"productId\":\"p1\"")
                    .doesNotContain("笔记本");
        });
    }

    @Test
    void getOrderById_nonexistentOrder_returns404() throws Exception {
        String token = loginAs("alice", "123456");

        MvcResult result = mockMvc.perform(get("/api/orders/999999")
                        .header("Authorization", bearer(token)))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
        JsonNode json = readJson(result);
        assertThat(json.path("error").asText()).isEqualTo("订单不存在");
        assertThat(result.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain(ALICE_ADDRESS)
                .doesNotContain(ALICE_PHONE)
                .doesNotContain(BOB_ADDRESS)
                .doesNotContain(BOB_PHONE);
    }
}
