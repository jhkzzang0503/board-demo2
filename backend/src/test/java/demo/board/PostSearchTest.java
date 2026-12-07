package demo.board;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;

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

    @BeforeEach
    void 빈_목록에서_로그인() throws Exception {
        posts.deleteAll();
        client = new ApiClient(port);
        assertThat(client.login(ApiClient.createUser(users, encoder, UserRole.USER)).status()).isEqualTo(200);
    }

    private void save(String title, String content, String author) {
        posts.save(new Post(title, content, author));
    }

    private JsonNode list(String q, int page) throws Exception {
        var reply = client.get("/api/posts?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8) + "&page=" + page);
        assertThat(reply.status()).isEqualTo(200);
        return reply.body();
    }

    private static List<String> titles(JsonNode body) {
        List<String> titles = new ArrayList<>();
        body.get("items").forEach(item -> titles.add(item.get("title").asText()));
        return titles;
    }

    @Test
    void 제목과_본문과_작성자로_찾고_최신순이다() throws Exception {
        save("Apple 제목", "내용", "작성자");
        save("본문 일치", "내용에 APPLE 있음", "작성자");
        save("작성자 일치", "내용", "apple");
        save("관계 없는 글", "내용", "작성자");

        var body = list("aPpLe", 0);

        assertThat(titles(body)).containsExactly("작성자 일치", "본문 일치", "Apple 제목");
        assertThat(body.get("totalElements").asLong()).isEqualTo(3);
        assertThat(titles(list("  apple  ", 0))).hasSize(3);
    }

    @Test
    void 와일드카드_문자는_글자_그대로_찾는다() throws Exception {
        save("할인 50%", "내용", "작성자");
        save("a_b", "내용", "작성자");
        save("역슬래시 \\ 글", "내용", "작성자");
        save("평범한 글 axb", "내용", "작성자");

        assertThat(titles(list("%", 0))).containsExactly("할인 50%");
        assertThat(titles(list("_", 0))).containsExactly("a_b");
        assertThat(titles(list("\\", 0))).containsExactly("역슬래시 \\ 글");
        assertThat(titles(list("' or '1'='1", 0))).isEmpty();
    }

    @Test
    void 결과가_없으면_빈_목록이다() throws Exception {
        save("글", "내용", "작성자");

        var body = list("없는 검색어", 0);

        assertThat(body.get("items").isEmpty()).isTrue();
        assertThat(body.get("totalElements").asLong()).isZero();
        assertThat(body.get("totalPages").asInt()).isZero();
    }

    @Test
    void 스물한_건은_20건과_1건으로_나뉜다() throws Exception {
        for (int i = 1; i <= 21; i++) {
            save("글 " + i, "내용", "작성자");
        }

        // 검색어가 없을 때와 있을 때 모두
        for (String q : new String[] {"", "글"}) {
            var first = list(q, 0);
            assertThat(titles(first)).hasSize(20).startsWith("글 21", "글 20").endsWith("글 2");
            assertThat(first.get("page").asInt()).isZero();
            assertThat(first.get("size").asInt()).isEqualTo(20);
            assertThat(first.get("totalElements").asLong()).isEqualTo(21);
            assertThat(first.get("totalPages").asInt()).isEqualTo(2);

            var second = list(q, 1);
            assertThat(titles(second)).containsExactly("글 1");
            assertThat(second.get("page").asInt()).isEqualTo(1);

            assertThat(titles(list(q, 2))).isEmpty();
        }
    }

    @Test
    void 파라미터가_없으면_전체의_첫_페이지다() throws Exception {
        save("글", "내용", "작성자");

        var reply = client.get("/api/posts");

        assertThat(reply.status()).isEqualTo(200);
        assertThat(reply.body().get("page").asInt()).isZero();
        assertThat(titles(reply.body())).containsExactly("글");
    }

    @Test
    void 잘못된_검색어와_페이지는_400() throws Exception {
        assertThat(client.get("/api/posts?q=" + "a".repeat(100)).status()).isEqualTo(200);
        assertThat(client.get("/api/posts?page=" + Integer.MAX_VALUE / 20).status()).isEqualTo(200);

        String[] invalid = {"q=" + "a".repeat(101), "page=-1", "page=abc", "page=" + (Integer.MAX_VALUE / 20 + 1),
                "page=99999999999"};
        for (String query : invalid) {
            var reply = client.get("/api/posts?" + query);
            assertThat(reply.status()).as(query).isEqualTo(400);
            assertThat(reply.code()).as(query).isEqualTo("INVALID_INPUT");
        }
    }

    @Test
    void 비로그인_검색은_401() throws Exception {
        var reply = new ApiClient(port).get("/api/posts?q=a&page=0");

        assertThat(reply.status()).isEqualTo(401);
        assertThat(reply.code()).isEqualTo("AUTH_REQUIRED");
    }
}
