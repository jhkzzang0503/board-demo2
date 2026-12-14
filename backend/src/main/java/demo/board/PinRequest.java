package demo.board;

import jakarta.validation.constraints.NotNull;

/** 공지 고정 · 해제 요청. */
public record PinRequest(@NotNull Boolean pinned) {
}
