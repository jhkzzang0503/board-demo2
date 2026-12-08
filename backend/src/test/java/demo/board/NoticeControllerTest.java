package demo.board;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

    private ApiClient login(UserRole role) throws Exception {
        var client = new ApiClient(port);
        assertThat(client.login(ApiClient.createUser(users, encoder, role)).status()).isEqualTo(200);
        return client;
    }

    private static List<String> titles(JsonNode list) {
        List<String> titles = new ArrayList<>();
        list.forEach(n -> titles.add(n.get("title").asText()));
        return titles;
    }

    @Test
    void 관리자가_고정한_공지만_일반_사용자에게_보인다() throws Exception {
        var admin = login(UserRole.ADMIN);
        var user = login(UserRole.USER);
        String title = "공지" + UUID.randomUUID();

        var created = admin.write("POST", "/api/notices", Map.of("title", title, "content", "내용", "pinned", false));
        assertThat(created.status()).isEqualTo(201);
        assertThat(titles(user.get("/api/notices").body())).doesNotContain(title);
        assertThat(titles(admin.get("/api/notices").body())).contains(title);

        String pin = "/api/notices/" + created.body().get("id").asLong() + "/pin";
        assertThat(admin.write("PUT", pin, Map.of("pinned", true)).status()).isEqualTo(200);
        assertThat(titles(user.get("/api/notices").body())).contains(title);
    }

    @Test
    void 일반_사용자의_작성과_고정은_403() throws Exception {
        var user = login(UserRole.USER);
        Notice saved = notices.save(new Notice("해제된 공지", "내용", "관리자", false));
        long before = notices.count();

        var create = user.write("POST", "/api/notices", Map.of("title", "제목", "content", "내용", "pinned", true));
        assertThat(create.status()).isEqualTo(403);
        assertThat(create.code()).isEqualTo("FORBIDDEN");
        var pin = user.write("PUT", "/api/notices/" + saved.getId() + "/pin", Map.of("pinned", true));
        assertThat(pin.status()).isEqualTo(403);
        assertThat(notices.count()).isEqualTo(before);
        assertThat(notices.findById(saved.getId()).orElseThrow().isPinned()).isFalse();
    }

    @Test
    void 검색어가_제목_내용_작성자에_맞는_공지만() throws Exception {
        var user = login(UserRole.USER);
        String key = "k" + UUID.randomUUID().toString().substring(0, 8);
        notices.save(new Notice("제목 " + key.toUpperCase(), "내용", "관리자", true));
        notices.save(new Notice("본문 일치", key, "관리자", true));
        notices.save(new Notice("작성자 일치", "내용", key, true));
        notices.save(new Notice("불일치", "내용", "관리자", true));

        assertThat(titles(user.get("/api/notices?q=" + key).body()))
                .containsExactly("작성자 일치", "본문 일치", "제목 " + key.toUpperCase());
    }
}
