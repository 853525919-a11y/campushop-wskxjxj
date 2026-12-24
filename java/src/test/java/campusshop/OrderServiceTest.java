package campusshop;

import campusshop.web.FakePaymentGateway;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class OrderServiceTest {

    @ParameterizedTest(name = "[{index}] buyCount={0}, 初始库存={1}, 订单金额={2}, 通知={3} => {4}")
    @CsvSource({
            "2,5,100.00,SENT,SUCCESS,下单成功,3",
            "2,1,100.00,NONE,INSUFFICIENT_STOCK,库存不足,1",
            "2,1,5000.01,NONE,INSUFFICIENT_STOCK,库存不足,1",
            "2,2,100.00,SENT,SUCCESS,下单成功,0",
            "2,3,100.00,SENT,SUCCESS,下单成功,1",
            "1,1,50.00,SENT,SUCCESS,下单成功,0",
            "1,0,50.00,NONE,INSUFFICIENT_STOCK,库存不足,0",
            "98,100,4000.00,SENT,SUCCESS,下单成功,2",
            "99,100,4000.00,SENT,SUCCESS,下单成功,1",
            "2,5,5000.00,SENT,SUCCESS,下单成功,3",
            "2,5,5000.01,NONE,PAYMENT_FAILED,支付失败,5",
            "2,5,100.00,FAIL,SUCCESS,下单成功,3"
    })
    void placeOrder_validBusinessScenario_returnsExpectedResult(
            int buyCount,
            int initialStock,
            String orderAmount,
            String notificationMode,
            String expectedStatus,
            String expectedMessage,
            int expectedFinalStock) {
        TrackingPaymentGateway paymentGateway = new TrackingPaymentGateway();
        FakeInventoryRepository inventory = new FakeInventoryRepository(initialStock);
        RecordingNotificationSender notificationSender =
                new RecordingNotificationSender("FAIL".equals(notificationMode));
        OrderService orderService = new OrderService(paymentGateway, inventory, notificationSender);

        BigDecimal total = new BigDecimal(orderAmount);
        Order order = new Order("u1", "p1", buyCount, total);

        OrderResult result = orderService.placeOrder(order);

        OrderStatus status = OrderStatus.valueOf(expectedStatus);
        assertEquals(status, result.getStatus());
        assertEquals(expectedMessage, result.getMessage());
        if (status == OrderStatus.SUCCESS) {
            assertNotNull(result.getOrderId());
            assertFalse(result.getOrderId().isBlank());
        }

        assertEquals(expectedFinalStock, inventory.getStock("p1"));

        int expectedPaymentCalls = status == OrderStatus.INSUFFICIENT_STOCK ? 0 : 1;
        assertEquals(expectedPaymentCalls, paymentGateway.chargeCalls);
        if (expectedPaymentCalls == 1) {
            assertEquals(0, total.compareTo(paymentGateway.lastAmount));
        }

        int expectedDeductCalls = status == OrderStatus.INSUFFICIENT_STOCK ? 0 : 1;
        assertEquals(expectedDeductCalls, inventory.deductCalls);

        int expectedRestoreCalls = status == OrderStatus.PAYMENT_FAILED ? 1 : 0;
        assertEquals(expectedRestoreCalls, inventory.restoreCalls);

        int expectedNotificationCalls = "NONE".equals(notificationMode) ? 0 : 1;
        assertEquals(expectedNotificationCalls, notificationSender.attempts);
        if ("SENT".equals(notificationMode)) {
            assertEquals(1, notificationSender.sent.size());
            assertEquals("u1", notificationSender.sent.get(0).userId());
        } else {
            assertEquals(0, notificationSender.sent.size());
        }
    }

    private static final class TrackingPaymentGateway implements PaymentGateway {
        private final FakePaymentGateway delegate = new FakePaymentGateway();
        private int chargeCalls;
        private BigDecimal lastAmount;

        @Override
        public boolean charge(String userId, BigDecimal amount) {
            chargeCalls++;
            lastAmount = amount;
            return delegate.charge(userId, amount);
        }
    }

    private static final class FakeInventoryRepository implements InventoryRepository {
        private int stock;
        private int deductCalls;
        private int restoreCalls;

        private FakeInventoryRepository(int initialStock) {
            this.stock = initialStock;
        }

        @Override
        public int getStock(String productId) {
            return stock;
        }

        @Override
        public void deduct(String productId, int quantity) {
            deductCalls++;
            stock -= quantity;
        }

        @Override
        public void restore(String productId, int quantity) {
            restoreCalls++;
            stock += quantity;
        }
    }

    private static final class RecordingNotificationSender implements NotificationSender {
        private final boolean fail;
        private final List<Notification> sent = new ArrayList<>();
        private int attempts;

        private RecordingNotificationSender(boolean fail) {
            this.fail = fail;
        }

        @Override
        public void send(Notification notification) {
            attempts++;
            if (fail) {
                throw new RuntimeException("通知发送失败");
            }
            sent.add(notification);
        }
    }
}
