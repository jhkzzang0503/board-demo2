package demo.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NoticeControllerTest {

    @LocalServerPort
    int port;

    @Autowired
    NoticeRepository notices;

    @Autowired
    UserRepository users;

    @Autowired
    PasswordEncoder encoder;

    ApiClient admin;
    ApiClient user;

    @BeforeEach
    void 준비() throws Exception {
        notices.deleteAll();
        admin = login(UserRole.ADMIN);
        user = login(UserRole.USER);
    }

    private ApiClient login(UserRole role) throws Exception {
        var client = new ApiClient(port);
        assertThat(client.login(ApiClient.createUser(users, encoder, role)).status()).isEqualTo(200);
        return client;
    }

    private ApiClient.Reply write(ApiClient client, String title, String content, boolean pinned) throws Exception {
        return client.write("POST", "/api/notices", Map.of("title", title, "content", content, "pinned", pinned));
    }

    @Test
    void 관리자가_고정한_공지가_보인다() throws Exception {
        assertThat(write(admin, "고정", "내용", true).status()).isEqualTo(201);
        long later = write(admin, "나중에 고정", "내용", false).body().get("id").asLong();
        assertThat(user.get("/api/notices").body()).hasSize(1);

        assertThat(admin.write("PUT", "/api/notices/" + later + "/pin", Map.of("pinned", true)).status())
                .isEqualTo(200);
        var list = user.get("/api/notices").body();
        assertThat(list).hasSize(2);
        assertThat(list.get(0).get("title").asText()).isEqualTo("나중에 고정");

        admin.write("PUT", "/api/notices/" + later + "/pin", Map.of("pinned", false));
        assertThat(user.get("/api/notices").body()).hasSize(1);
    }

    @Test
    void 일반_사용자의_작성과_고정은_403() throws Exception {
        long id = write(admin, "공지", "내용", false).body().get("id").asLong();

        var create = write(user, "가짜 공지", "내용", true);
        assertThat(create.status()).isEqualTo(403);
        assertThat(create.code()).isEqualTo("FORBIDDEN");
        assertThat(user.write("PUT", "/api/notices/" + id + "/pin", Map.of("pinned", true)).status()).isEqualTo(403);

        assertThat(notices.count()).isEqualTo(1);
        assertThat(notices.findById(id).orElseThrow().isPinned()).isFalse();
    }

    @Test
    void q_는_제목과_본문이_일치하는_고정_공지만_없으면_고정_전체() throws Exception {
        write(admin, "Server 점검", "내용", true);
        write(admin, "안내", "server 교체", true);
        write(admin, "휴무", "내용", true);
        write(admin, "server 초안", "고정 안 함", false);

        assertThat(user.get("/api/notices?q=SERVER").body()).hasSize(2);
        assertThat(user.get("/api/notices?q=%25").body()).isEmpty();
        assertThat(user.get("/api/notices").body()).hasSize(3);
        assertThat(user.get("/api/notices?q=").body()).hasSize(3);
    }

    @Test
    void 비로그인은_401_입력_오류는_400_없는_공지는_404() throws Exception {
        assertThat(new ApiClient(port).get("/api/notices").status()).isEqualTo(401);
        assertThat(write(admin, " ", "내용", true).status()).isEqualTo(400);
        assertThat(admin.write("PUT", "/api/notices/999999/pin", Map.of("pinned", true)).status()).isEqualTo(404);
    }
}
