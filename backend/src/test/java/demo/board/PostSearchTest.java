package demo.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 검색 · 페이지. 시험 DB 를 같이 쓰므로 실행마다 새 낱말로 찾는다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PostSearchTest {

    @LocalServerPort
    int port;

    @Autowired
    PostRepository posts;

    @Autowired
    UserRepository users;

    @Autowired
    PasswordEncoder encoder;

    ApiClient client;
    String word;

    @BeforeEach
    void 로그인() throws Exception {
        client = new ApiClient(port);
        assertThat(client.login(ApiClient.createUser(users, encoder, UserRole.USER)).status()).isEqualTo(200);
        word = "w" + UUID.randomUUID().toString().substring(0, 8);
    }

    private ApiClient.Reply search(String q, int page) throws Exception {
        return client.get("/api/posts?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8) + "&page=" + page);
    }

    private Long save(String title, String content, String author) {
        return posts.save(new Post(title, content, author)).getId();
    }

    @Test
    void 제목_본문_작성자로_찾고_최신순이다() throws Exception {
        Long byTitle = save("앞 " + word, "내용", "작성자");
        Long byContent = save("제목", word + " 뒤", "작성자");
        Long byAuthor = save("제목", "내용", word.toUpperCase());
        save("다른 글", "내용", "작성자");

        var reply = search(word, 0);

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.body().get("items").findValuesAsText("id"))
                .containsExactly(byAuthor.toString(), byContent.toString(), byTitle.toString());
    }

    @Test
    void 일치하는_글이_없으면_빈_목록이다() throws Exception {
        var reply = search(word, 0);

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.body().get("items")).isEmpty();
        assertThat(reply.body().get("totalElements").asLong()).isZero();
    }

    @Test
    void _21건은_20건과_1건으로_나뉜다() throws Exception {
        for (int i = 0; i < 21; i++) {
            save(word + " " + i, "내용", "작성자");
        }

        var first = search(word, 0).body();
        var second = search(word, 1).body();

        assertThat(first.get("items")).hasSize(20);
        assertThat(first.get("totalPages").asInt()).isEqualTo(2);
        assertThat(second.get("items")).hasSize(1);
        assertThat(second.get("items").get(0).get("title").asText()).isEqualTo(word + " 0");
    }

    @Test
    void 범위를_벗어난_요청은_400() throws Exception {
        assertThat(search("가".repeat(101), 0).status()).isEqualTo(400);
        assertThat(search("", -1).status()).isEqualTo(400);
    }
}
