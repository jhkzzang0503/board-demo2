package demo.board;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Entity
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false, length = 4000)
    private String content;

    @Column(nullable = false)
    private String author;

    /** 작성 사용자. 비어 있는 글은 아무도 삭제할 수 없다. */
    private Long authorId;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    /** 마지막 수정 시각. 수정한 적이 없으면 null. */
    private LocalDateTime updatedAt;

    protected Post() {
    }

    public Post(String title, String content, String author) {
        this(title, content, author, null);
    }

    public Post(String title, String content, String author, Long authorId) {
        this.title = title;
        this.content = content;
        this.author = author;
        this.authorId = authorId;
        this.createdAt = LocalDateTime.now();
    }

    /** 제목 · 본문만 바꾼다. 작성자 · 작성 시각은 그대로다. */
    public void edit(String title, String content) {
        this.title = title;
        this.content = content;
        // 저장 칸(timestamp(6))과 같은 정밀도로 맞춰 수정 응답과 다음 조회 값이 같게 한다
        this.updatedAt = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getAuthor() { return author; }
    public Long getAuthorId() { return authorId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
