package demo.board;

import java.util.List;
import org.springframework.data.domain.Page;

/** 목록 응답. page 는 0부터. */
public record PostPage(List<Post> items, int page, int size, long totalElements, int totalPages) {

    static PostPage of(Page<Post> result) {
        return new PostPage(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }
}
