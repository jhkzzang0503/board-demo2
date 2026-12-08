package demo.board;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 공지 작성 요청. 한도는 게시글과 같다. */
public record NoticeRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 4000) String content,
        @NotNull Boolean pinned) {
}
