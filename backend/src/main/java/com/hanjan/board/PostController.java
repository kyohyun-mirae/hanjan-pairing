package com.hanjan.board;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.hanjan.board.BoardDtos.CommentRequest;
import com.hanjan.board.BoardDtos.PostDetail;
import com.hanjan.board.BoardDtos.PostRequest;
import com.hanjan.board.BoardDtos.PostSummary;
import com.hanjan.board.BoardDtos.VoteRequest;
import com.hanjan.common.PageResponse;
import com.hanjan.user.CurrentUser;
import com.hanjan.user.User;

import jakarta.validation.Valid;

/**
 * GET  은 비회원도 가능 (@CurrentUser(required = false))
 * POST·DELETE 는 회원만 (@CurrentUser → 로그인 안 했으면 401). 삭제는 본인 또는 관리자
 */
@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }

    /** GET /api/posts?filter=all|best&page=0&size=10 → { content, page, size, totalElements, totalPages, last } */
    @GetMapping
    public PageResponse<PostSummary> list(@RequestParam(defaultValue = "all") String filter,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "" + PostService.DEFAULT_PAGE_SIZE) int size) {
        return postService.list("best".equals(filter), page, size);
    }

    @GetMapping("/{id}")
    public PostDetail detail(@PathVariable Long id, @CurrentUser(required = false) User viewer) {
        return postService.detail(id, viewer);
    }

    @PostMapping
    public ResponseEntity<PostDetail> create(@CurrentUser User user, @Valid @RequestBody PostRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(postService.create(user, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@CurrentUser User user, @PathVariable Long id) {
        postService.delete(user, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/comments")
    public PostDetail comment(@CurrentUser User user, @PathVariable Long id, @Valid @RequestBody CommentRequest request) {
        return postService.addComment(user, id, request);
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    public PostDetail deleteComment(@CurrentUser User user, @PathVariable Long id, @PathVariable Long commentId) {
        return postService.deleteComment(user, id, commentId);
    }

    @PostMapping("/{id}/votes")
    public PostDetail vote(@CurrentUser User user, @PathVariable Long id, @Valid @RequestBody VoteRequest request) {
        return postService.vote(user, id, request.type());
    }
}
