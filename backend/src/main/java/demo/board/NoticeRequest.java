package demo.board;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 공지 쓰기 요청. 길이는 게시글과 같다. pinned 를 빼면 고정하지 않는다. */
public record NoticeRequest(
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 4000) String content,
        boolean pinned) {
}
