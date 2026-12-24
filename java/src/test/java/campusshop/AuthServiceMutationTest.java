package campusshop;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuthServiceMutationTest {

    @Test
    void login_sameUserTwice_generatesDifferentTokens() {
        AuthService auth = new AuthService(List.of(
                new User("alice", "123456", "学生公寓 3 栋 402", "13800000001")));

        String firstToken = auth.login("alice", "123456");
        String secondToken = auth.login("alice", "123456");

        assertThat(firstToken).isNotNull();
        assertThat(secondToken).isNotNull().isNotEqualTo(firstToken);
    }
}
