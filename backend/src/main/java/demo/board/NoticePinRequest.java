package demo.board;

import jakarta.validation.constraints.NotNull;

public record NoticePinRequest(@NotNull Boolean pinned) {
}
