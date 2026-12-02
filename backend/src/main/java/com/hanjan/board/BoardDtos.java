package com.hanjan.board;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class BoardDtos {

    private BoardDtos() {}

    public record PostRequest(
            @NotBlank(message = "제목을 입력하세요.") @Size(max = 60, message = "제목은 60자까지 쓸 수 있어요.") String title,
            @NotBlank(message = "내용을 입력하세요.") @Size(max = 3000, message = "내용은 3000자까지 쓸 수 있어요.") String content) {}

    public record CommentRequest(
            @NotBlank(message = "댓글을 입력하세요.") @Size(max = 300, message = "댓글은 300자까지 쓸 수 있어요.") String content) {}

    public record VoteRequest(@NotNull(message = "추천인지 비추천인지 알려주세요.") VoteType type) {}

    public record PostSummary(Long id, String title, String author, int up, int commentCount, boolean best, LocalDateTime createdAt) {}

    /** canDelete: 내 댓글이거나 관리자면 true (삭제 버튼 표시용) */
    public record CommentResponse(Long id, String author, String content, LocalDateTime createdAt, boolean canDelete) {}

    /**
     * myVote: 로그인한 회원이 누른 추천(UP/DOWN), 안 눌렀거나 비회원이면 null
     * mine: 내 글인지, canDelete: 내 글이거나 관리자면 true (삭제 버튼 표시용)
     */
    public record PostDetail(Long id, String title, String content, String author, int up, int down, boolean best,
                             LocalDateTime createdAt, List<CommentResponse> comments, VoteType myVote, boolean mine,
                             boolean canDelete) {}
}
