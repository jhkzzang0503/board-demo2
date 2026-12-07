package demo.board;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Long> {

    List<Post> findAllByOrderByIdDesc();

    /** 제목 · 본문 · 작성자 부분 일치(대소문자 무시). LIKE 대신 locate 를 써서 % · _ 도 글자 그대로 찾는다. */
    @Query("""
            select p from Post p
            where locate(lower(:q), lower(p.title)) > 0
               or locate(lower(:q), lower(p.content)) > 0
               or locate(lower(:q), lower(p.author)) > 0
            """)
    Page<Post> search(@Param("q") String q, Pageable pageable);
}
