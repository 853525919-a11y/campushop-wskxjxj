package campusshop;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class OrderServiceNotificationLogTest {

    @Test
    void placeOrder_notificationFails_logsFailureWithOrderId() {
        InventoryRepository inventory = new InventoryRepository() {
            private int stock = 5;

            @Override
            public int getStock(String productId) {
                return stock;
            }

            @Override
            public void deduct(String productId, int quantity) {
                stock -= quantity;
            }

            @Override
            public void restore(String productId, int quantity) {
                stock += quantity;
            }
        };
        PaymentGateway paymentGateway = (userId, amount) -> true;
        NotificationSender notificationSender = notification -> {
            throw new RuntimeException("通知通道不可用");
        };
        OrderService orderService = new OrderService(paymentGateway, inventory, notificationSender);

        ByteArrayOutputStream capturedErr = new ByteArrayOutputStream();
        PrintStream originalErr = System.err;
        OrderResult result;
        try {
            System.setErr(new PrintStream(capturedErr, true, StandardCharsets.UTF_8));
            result = orderService.placeOrder(new Order("u1", "p1", 2, new BigDecimal("100.00")));
        } finally {
            System.setErr(originalErr);
        }

        assertThat(result.getStatus()).isEqualTo(OrderStatus.SUCCESS);
        String errText = capturedErr.toString(StandardCharsets.UTF_8);
        assertThat(errText)
                .contains("通知发送失败")
                .contains(result.getOrderId());
    }
}
