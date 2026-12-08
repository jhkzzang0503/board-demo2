package demo.board;

import static org.assertj.core.api.Assertions.assertThat;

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

/** 목록의 검색과 페이지 나누기 (#4). */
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

    private Long save(String title, String content, String author) {
        return posts.save(new Post(title, content, author)).getId();
    }

    private ApiClient.Reply search(String q) throws Exception {
        return client.get("/api/posts?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8));
    }

    private static List<Long> ids(ApiClient.Reply reply) {
        assertThat(reply.status()).isEqualTo(200);
        List<Long> ids = new ArrayList<>();
        reply.body().get("items").forEach(item -> ids.add(item.get("id").asLong()));
        return ids;
    }

    @Test
    void 제목_본문_작성자로_찾고_최신순이다() throws Exception {
        Long byTitle = save("사과 소식", "내용", "홍보");
        Long byContent = save("제목", "빨간 사과 이야기", "홍보");
        Long byAuthor = save("제목", "내용", "사과지기");
        save("배 소식", "내용", "홍보");

        var reply = search("사과");

        assertThat(ids(reply)).containsExactly(byAuthor, byContent, byTitle);
        assertThat(reply.body().get("totalElements").asLong()).isEqualTo(3);
    }

    @Test
    void 대소문자를_구분하지_않고_앞뒤_공백은_무시한다() throws Exception {
        Long id = save("Release Note", "내용", "개발");

        assertThat(ids(search("  rELEASE  "))).containsExactly(id);
    }

    @Test
    void 특수문자는_글자_그대로_찾는다() throws Exception {
        Long percent = save("달성 100%", "내용", "개발");
        Long underscore = save("a_b", "내용", "개발");
        Long backslash = save("경로 c" + (char) 92 + "d", "내용", "개발");
        save("평범한 글 axb", "내용", "개발");

        assertThat(ids(search("%"))).containsExactly(percent);
        assertThat(ids(search("_"))).containsExactly(underscore);
        assertThat(ids(search(String.valueOf((char) 92)))).containsExactly(backslash);
        assertThat(ids(search("' or '1'='1"))).isEmpty();
    }

    @Test
    void 일치하는_글이_없으면_빈_목록이다() throws Exception {
        save("제목", "내용", "개발");

        var reply = search("없는검색어");

        assertThat(ids(reply)).isEmpty();
        assertThat(reply.body().get("totalElements").asLong()).isZero();
        assertThat(reply.body().get("totalPages").asInt()).isZero();
    }

    @Test
    void 스물한_건은_20건과_1건으로_나뉜다() throws Exception {
        List<Long> newestFirst = new ArrayList<>();
        for (int i = 0; i < 21; i++) {
            newestFirst.add(0, save("페이지 " + i, "내용", "개발"));
        }

        // 전체 목록과 검색 결과 모두 같은 경계
        for (String query : new String[] {"", "q=" + URLEncoder.encode("페이지", StandardCharsets.UTF_8) + "&"}) {
            var first = client.get("/api/posts?" + query);
            var second = client.get("/api/posts?" + query + "page=1");

            assertThat(ids(first)).containsExactlyElementsOf(newestFirst.subList(0, 20));
            assertThat(ids(second)).containsExactly(newestFirst.get(20));
            assertThat(first.body().get("page").asInt()).isZero();
            assertThat(second.body().get("page").asInt()).isEqualTo(1);
            assertThat(first.body().get("size").asInt()).isEqualTo(20);
            assertThat(first.body().get("totalElements").asLong()).isEqualTo(21);
            assertThat(first.body().get("totalPages").asInt()).isEqualTo(2);
        }
        assertThat(ids(client.get("/api/posts?page=2"))).isEmpty();
    }

    @Test
    void 페이지와_검색어가_범위를_벗어나면_400() throws Exception {
        assertThat(search("가".repeat(100)).status()).isEqualTo(200);
        assertThat(client.get("/api/posts?page=1000000").status()).isEqualTo(200);

        for (var reply : List.of(search("가".repeat(101)), client.get("/api/posts?page=-1"),
                client.get("/api/posts?page=1000001"), client.get("/api/posts?page=abc"))) {
            assertThat(reply.status()).isEqualTo(400);
            assertThat(reply.code()).isEqualTo("INVALID_INPUT");
        }
    }

    @Test
    void 비로그인_검색은_401() throws Exception {
        assertThat(new ApiClient(port).get("/api/posts?q=a&page=0").status()).isEqualTo(401);
    }
}
