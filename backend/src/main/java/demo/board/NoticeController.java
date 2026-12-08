package demo.board;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** 공지. 게시글 목록 API 와 분리한다. 쓰기 · 고정의 관리자 확인은 {@link SecurityConfig} 에서 한다. */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private static final Logger log = LoggerFactory.getLogger(NoticeController.class);

    private final NoticeRepository notices;

    public NoticeController(NoticeRepository notices) {
        this.notices = notices;
    }

    /** 고정한 공지. 관리자에게는 다시 고정할 수 있게 고정하지 않은 것도 뒤에 붙여 준다. */
    @GetMapping
    public List<Notice> list(@RequestParam(defaultValue = "") @Size(max = 255) String q,
            @AuthenticationPrincipal BoardUser user) {
        return notices.search(q.strip(), user.getRole() == UserRole.ADMIN);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Notice create(@Valid @RequestBody NoticeRequest req, @AuthenticationPrincipal BoardUser user) {
        Notice notice = notices.save(new Notice(req.title().strip(), req.content(),
                user.getDisplayName(), user.getId(), req.pinned()));
        log.info("공지 작성: userId={} noticeId={} pinned={}", user.getId(), notice.getId(), notice.isPinned());
        return notice;
    }

    @PutMapping("/{id}/pin")
    public Notice pin(@PathVariable Long id, @Valid @RequestBody NoticePinRequest req,
            @AuthenticationPrincipal BoardUser user) {
        Notice notice = notices.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "공지가 없습니다"));
        boolean before = notice.isPinned();
        notice.pin(req.pinned());
        Notice saved = notices.save(notice);
        log.info("공지 고정 변경: userId={} noticeId={} {} -> {}", user.getId(), id, before, saved.isPinned());
        return saved;
    }
}
