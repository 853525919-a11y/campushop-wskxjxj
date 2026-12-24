package campusshop;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CartMutationTest {

    private static final Product NOTEBOOK = new Product("p1", "笔记本", new BigDecimal("50.00"));
    private static final Product PEN = new Product("p2", "中性笔", new BigDecimal("2.50"));

    @Test
    void isEmpty_withItemInCart_returnsFalse() {
        Cart cart = new Cart();
        cart.add(NOTEBOOK, 1);

        assertThat(cart.isEmpty()).isFalse();
    }

    @Test
    void remove_oneOfTwoProducts_keepsRemainingProduct() {
        Cart cart = new Cart();
        cart.add(NOTEBOOK, 1);
        cart.add(PEN, 1);

        cart.remove("p1");

        assertThat(cart.getItems())
                .extracting(CartItem::productId)
                .containsExactly("p2");
    }
}
