package demo.board;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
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

/** 공지. 작성 · 고정의 관리자 권한은 {@link SecurityConfig} 에서 확인한다. */
@RestController
@RequestMapping("/api/notices")
public class NoticeController {

    private final NoticeRepository notices;

    public NoticeController(NoticeRepository notices) {
        this.notices = notices;
    }

    /** 고정 공지 전체. q 가 있으면 제목 · 본문에 q 가 들어 있는 것만 (대소문자 무시). */
    @GetMapping
    public List<Notice> list(@RequestParam(defaultValue = "") String q) {
        String word = q.strip().toLowerCase(Locale.ROOT);
        // 고정 공지는 몇 건 안 되므로 읽어서 거른다
        return notices.findByPinnedTrueOrderByIdDesc().stream()
                .filter(n -> contains(n.getTitle(), word) || contains(n.getContent(), word))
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
        notice.pin(req.pinned());
        return notices.save(notice);
    }

    private static boolean contains(String text, String word) {
        return text.toLowerCase(Locale.ROOT).contains(word);
    }
}
