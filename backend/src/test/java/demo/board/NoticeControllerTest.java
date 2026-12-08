package demo.board;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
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
    PostRepository posts;

    @Autowired
    UserRepository users;

    @Autowired
    PasswordEncoder encoder;

    ApiClient admin;
    ApiClient user;
    ApiClient.Credentials adminAccount;

    @BeforeEach
    void 로그인() throws Exception {
        notices.deleteAll();
        adminAccount = ApiClient.createUser(users, encoder, UserRole.ADMIN);
        admin = new ApiClient(port);
        assertThat(admin.login(adminAccount).status()).isEqualTo(200);
        user = new ApiClient(port);
        assertThat(user.login(ApiClient.createUser(users, encoder, UserRole.USER)).status()).isEqualTo(200);
    }

    @AfterEach
    void 정리() {
        notices.deleteAll();
    }

    private long write(String title, String content, boolean pinned) throws Exception {
        var reply = admin.write("POST", "/api/notices", Map.of("title", title, "content", content, "pinned", pinned));
        assertThat(reply.status()).isEqualTo(201);
        return reply.body().get("id").asLong();
    }

    private ApiClient.Reply pin(ApiClient client, long id, boolean pinned) throws Exception {
        return client.write("PUT", "/api/notices/" + id + "/pin", Map.of("pinned", pinned));
    }

    private static List<String> titles(ApiClient client, String q) throws Exception {
        var reply = client.get("/api/notices?q=" + URLEncoder.encode(q, StandardCharsets.UTF_8));
        assertThat(reply.status()).isEqualTo(200);
        List<String> titles = new ArrayList<>();
        reply.body().forEach(n -> titles.add(n.get("title").asText()));
        return titles;
    }

    @Test
    void 관리자가_고정한_공지가_최신순으로_보인다() throws Exception {
        long first = write("먼저 쓴 공지", "내용", false);
        write("나중 공지", "내용", true);
        assertThat(titles(user, "")).containsExactly("나중 공지");

        assertThat(pin(admin, first, true).body().get("pinned").asBoolean()).isTrue();
        assertThat(titles(user, "")).containsExactly("나중 공지", "먼저 쓴 공지");

        var shown = user.get("/api/notices").body().get(0);
        assertThat(shown.get("author").asText()).isEqualTo(adminAccount.displayName());
        assertThat(shown.get("authorId").asLong()).isEqualTo(adminAccount.id());
    }

    @Test
    void 고정을_풀면_사용자에게는_안_보이고_관리자에게는_뒤에_보인다() throws Exception {
        long id = write("풀 공지", "내용", true);
        write("고정 공지", "내용", true);
        write("임시 공지", "내용", false);

        assertThat(pin(admin, id, false).status()).isEqualTo(200);

        assertThat(titles(user, "")).containsExactly("고정 공지");
        assertThat(titles(admin, "")).containsExactly("고정 공지", "임시 공지", "풀 공지");
    }

    @Test
    void 일반_사용자의_작성과_고정은_403() throws Exception {
        long id = write("관리자 공지", "내용", false);

        var create = user.write("POST", "/api/notices", Map.of("title", "제목", "content", "내용", "pinned", true));
        assertThat(create.status()).isEqualTo(403);
        assertThat(create.code()).isEqualTo("FORBIDDEN");
        var change = pin(user, id, true);
        assertThat(change.status()).isEqualTo(403);
        assertThat(change.code()).isEqualTo("FORBIDDEN");

        assertThat(notices.count()).isEqualTo(1);
        assertThat(notices.findById(id).orElseThrow().isPinned()).isFalse();
    }

    @Test
    void 비로그인은_401_이고_CSRF_토큰_없는_쓰기는_403() throws Exception {
        var anonymous = new ApiClient(port);
        assertThat(anonymous.get("/api/notices").status()).isEqualTo(401);
        var body = Map.of("title", "제목", "content", "내용", "pinned", true);
        assertThat(anonymous.write("POST", "/api/notices", body).status()).isEqualTo(401);

        var noToken = admin.send("POST", "/api/notices", body, null);
        assertThat(noToken.status()).isEqualTo(403);
        assertThat(noToken.code()).isEqualTo("CSRF_INVALID");
        assertThat(notices.count()).isZero();
    }

    @Test
    void 검색어와_일치하는_고정_공지만_준다() throws Exception {
        write("점검 안내", "토요일 작업", true);
        write("휴무", "Server 점검 예정", true);
        write("행사", "내용", true);
        write("점검 초안", "내용", false);

        assertThat(titles(user, "점검")).containsExactly("휴무", "점검 안내");
        assertThat(titles(user, " server ")).containsExactly("휴무");
        assertThat(titles(user, adminAccount.displayName())).hasSize(3);
        assertThat(titles(user, "없는 말")).isEmpty();
        assertThat(titles(user, "   ")).hasSize(3);
    }

    @Test
    void 검색어의_퍼센트와_밑줄은_글자_그대로_찾는다() throws Exception {
        write("할인 50% 안내", "내용", true);
        write("파일 a_b", "내용", true);
        write("그 밖 axb", "내용", true);

        assertThat(titles(user, "%")).containsExactly("할인 50% 안내");
        assertThat(titles(user, "a_b")).containsExactly("파일 a_b");
    }

    @Test
    void 잘못된_입력은_400_없는_공지는_404() throws Exception {
        for (var body : List.of(
                Map.of("title", "   ", "content", "내용"),
                Map.of("title", "가".repeat(256), "content", "내용"),
                Map.of("title", "제목", "content", "나".repeat(4001)))) {
            assertThat(admin.write("POST", "/api/notices", body).status()).isEqualTo(400);
        }
        long id = write("공지", "내용", false);
        assertThat(admin.write("PUT", "/api/notices/" + id + "/pin", Map.of()).status()).isEqualTo(400);
        var longQuery = user.get("/api/notices?q=" + "a".repeat(256));
        assertThat(longQuery.status()).isEqualTo(400);
        assertThat(longQuery.code()).isEqualTo("INVALID_INPUT");

        var missing = pin(admin, 999999, true);
        assertThat(missing.status()).isEqualTo(404);
        assertThat(missing.body().get("message").asText()).isEqualTo("공지가 없습니다");
    }

    @Test
    void 공지는_게시글_목록과_개수에_들어가지_않는다() throws Exception {
        long before = posts.count();
        int listed = user.get("/api/posts").body().size();

        write("공지", "내용", true);

        assertThat(user.get("/api/posts/count").body().get("count").asLong()).isEqualTo(before);
        assertThat(user.get("/api/posts").body()).hasSize(listed);
    }
}
