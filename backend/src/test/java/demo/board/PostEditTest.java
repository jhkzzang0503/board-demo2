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
class PostEditTest {

    @LocalServerPort
    int port;

    @Autowired
    PostRepository posts;

    @Autowired
    UserRepository users;

    @Autowired
    PasswordEncoder encoder;

    ApiClient client;
    long id;

    @BeforeEach
    void 글쓰기() throws Exception {
        client = new ApiClient(port);
        client.login(ApiClient.createUser(users, encoder, UserRole.USER));
        id = client.write("POST", "/api/posts", Map.of("title", "원래 제목", "content", "원래 내용"))
                .body().get("id").asLong();
    }

    private ApiClient.Reply edit(ApiClient who, String title, String content) throws Exception {
        return who.write("PUT", "/api/posts/" + id, Map.of("title", title, "content", content));
    }

    private void 원문_그대로() {
        Post post = posts.findById(id).orElseThrow();
        assertThat(post.getTitle()).isEqualTo("원래 제목");
        assertThat(post.getContent()).isEqualTo("원래 내용");
        assertThat(post.getUpdatedAt()).isNull();
    }

    @Test
    void 작성자가_수정하면_새_내용과_수정_시각이_조회된다() throws Exception {
        assertThat(client.get("/api/posts/" + id).body().get("updatedAt").isNull()).isTrue();

        assertThat(edit(client, "  새 제목  ", "새 내용").status()).isEqualTo(200);

        var read = client.get("/api/posts/" + id).body();
        assertThat(read.get("title").asText()).isEqualTo("새 제목");
        assertThat(read.get("content").asText()).isEqualTo("새 내용");
        assertThat(read.get("updatedAt").isTextual()).isTrue();
    }

    @Test
    void 다른_사용자와_비로그인의_수정은_거부되고_원문이_남는다() throws Exception {
        for (UserRole role : UserRole.values()) {
            var other = new ApiClient(port);
            other.login(ApiClient.createUser(users, encoder, role));
            assertThat(edit(other, "남의 수정", "내용").status()).isEqualTo(403);
        }
        assertThat(edit(new ApiClient(port), "비로그인 수정", "내용").status()).isEqualTo(401);
        원문_그대로();
    }

    @Test
    void 빈_제목은_저장되지_않는다() throws Exception {
        assertThat(edit(client, "", "새 내용").status()).isEqualTo(400);
        assertThat(edit(client, "   ", "새 내용").status()).isEqualTo(400);
        원문_그대로();
    }
}
