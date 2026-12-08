package demo.board;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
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

/** 공지. 작성 · 고정은 관리자만 — 권한 확인은 {@link SecurityConfig} 에서 한다. */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeRepository notices;

    public NoticeController(NoticeRepository notices) {
        this.notices = notices;
    }

    /** 고정된 공지. 관리자에게는 다시 고정할 수 있게 해제한 공지도 뒤에 붙여 준다. q 는 제목 · 내용 · 작성자 부분 일치. */
    @GetMapping
    public List<Notice> list(@RequestParam(defaultValue = "") String q, @AuthenticationPrincipal BoardUser user) {
        String keyword = q.strip().toLowerCase(Locale.ROOT);
        return notices.findAllByOrderByIdDesc().stream()
                .filter(n -> n.isPinned() || user.getRole() == UserRole.ADMIN)
                .filter(n -> Stream.of(n.getTitle(), n.getContent(), n.getAuthor())
                        .anyMatch(text -> text.toLowerCase(Locale.ROOT).contains(keyword)))
                .sorted((a, b) -> Boolean.compare(b.isPinned(), a.isPinned()))
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Notice create(@Valid @RequestBody NoticeRequest req, @AuthenticationPrincipal BoardUser user) {
        return notices.save(new Notice(req.title().strip(), req.content(), user.getDisplayName(), req.pinned()));
    }

    @PutMapping("/{id}/pin")
    public Notice pin(@PathVariable Long id, @Valid @RequestBody PinRequest req) {
        Notice notice = notices.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "공지가 없습니다"));
        notice.setPinned(req.pinned());
        return notices.save(notice);
    }
}
