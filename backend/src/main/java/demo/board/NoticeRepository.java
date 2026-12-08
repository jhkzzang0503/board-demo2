package demo.board;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoticeRepository extends JpaRepository<Notice, Long> {

    /**
     * 고정한 것 먼저, 그 안에서는 최신순. q 가 빈 문자열이면 전부, 아니면 제목 · 본문 · 작성자에 들어 있는 것만
     * (대소문자 구분 없음). locate 를 써서 % · _ 도 글자 그대로 찾는다.
     */
    @Query("""
            select n from Notice n
            where (n.pinned = true or :includeUnpinned = true)
              and (:q = ''
                   or locate(lower(:q), lower(n.title)) > 0
                   or locate(lower(:q), lower(n.content)) > 0
                   or locate(lower(:q), lower(n.author)) > 0)
            order by n.pinned desc, n.id desc
            """)
    List<Notice> search(@Param("q") String q, @Param("includeUnpinned") boolean includeUnpinned);
}
