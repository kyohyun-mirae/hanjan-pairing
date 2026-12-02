package com.hanjan.board;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hanjan.board.BoardDtos.CommentRequest;
import com.hanjan.board.BoardDtos.CommentResponse;
import com.hanjan.board.BoardDtos.PostDetail;
import com.hanjan.board.BoardDtos.PostRequest;
import com.hanjan.board.BoardDtos.PostSummary;
import com.hanjan.common.AdminPolicy;
import com.hanjan.common.ApiException;
import com.hanjan.common.PageResponse;
import com.hanjan.user.User;

/**
 * 게시판. 읽기는 누구나, 글쓰기·댓글·추천은 회원만 (컨트롤러의 @CurrentUser로 보장)
 * 삭제: 글·댓글은 쓴 사람 본인, 관리자(dongdong)는 모든 글·댓글
 * 작성자·댓글을 지연 로딩(LAZY)하므로 응답을 만드는 동안 트랜잭션을 열어 둠(@Transactional)
 */
@Service
@Transactional
public class PostService {

    /** 추천이 이 수 이상이면 개념글 */
    public static final int BEST_LIMIT = 3;

    private final PostRepository postRepository;
    private final CommentRepository commentRepository;
    private final PostVoteRepository voteRepository;
    private final AdminPolicy adminPolicy;

    public PostService(PostRepository postRepository, CommentRepository commentRepository,
                       PostVoteRepository voteRepository, AdminPolicy adminPolicy) {
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
        this.voteRepository = voteRepository;
        this.adminPolicy = adminPolicy;
    }

    /** 한 페이지 글 수 기본값·최대값 */
    public static final int DEFAULT_PAGE_SIZE = 10;
    public static final int MAX_PAGE_SIZE = 50;

    /**
     * 글 목록 한 페이지 (page는 0부터).
     * 댓글 수는 글마다 댓글 목록을 읽어서 세는데, default_batch_fetch_size 덕분에 한 페이지 분량을 쿼리 한 번에 읽음
     */
    @Transactional(readOnly = true)
    public PageResponse<PostSummary> list(boolean bestOnly, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Post> posts = bestOnly
                ? postRepository.findByUpCountGreaterThanEqualOrderByIdDesc(BEST_LIMIT, pageable)
                : postRepository.findAllByOrderByIdDesc(pageable);
        return PageResponse.of(posts, p -> new PostSummary(p.getId(), p.getTitle(), p.getAuthor().getNickname(),
                p.getUpCount(), p.getComments().size(), p.getUpCount() >= BEST_LIMIT, p.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public PostDetail detail(Long id, User viewer) {
        return toDetail(find(id), viewer);
    }

    public PostDetail create(User author, PostRequest request) {
        Post post = postRepository.save(new Post(request.title().trim(), request.content().trim(), author));
        return toDetail(post, author);
    }

    public void delete(User user, Long id) {
        Post post = find(id);
        if (!post.getAuthor().getId().equals(user.getId()) && !adminPolicy.isAdmin(user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "내가 쓴 글만 삭제할 수 있어요.");
        }
        postRepository.delete(post);   // 댓글·추천 기록도 같이 삭제 (Post의 cascade)
    }

    public PostDetail deleteComment(User user, Long postId, Long commentId) {
        Post post = find(postId);
        Comment comment = post.getComments().stream()
                .filter(c -> c.getId().equals(commentId))
                .findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "댓글을 찾을 수 없어요. 이미 삭제됐을 수 있어요."));
        if (!comment.getAuthor().getId().equals(user.getId()) && !adminPolicy.isAdmin(user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "내가 쓴 댓글만 삭제할 수 있어요.");
        }
        post.getComments().remove(comment);   // orphanRemoval → post_comment에서 삭제
        return toDetail(post, user);
    }

    public PostDetail addComment(User user, Long id, CommentRequest request) {
        Post post = find(id);
        Comment comment = commentRepository.save(new Comment(post, user, request.content().trim()));
        post.getComments().add(comment);
        return toDetail(post, user);
    }

    public PostDetail vote(User user, Long id, VoteType type) {
        Post post = find(id);
        if (voteRepository.existsByPostAndUser(post, user)) {
            throw new ApiException(HttpStatus.CONFLICT, "이미 추천하거나 비추천한 글이에요.");
        }
        try {
            voteRepository.saveAndFlush(new PostVote(post, user, type));
        } catch (DataIntegrityViolationException e) {
            // 거의 동시에 두 번 누른 경우: UNIQUE(post_id, user_id) 제약에 걸림
            throw new ApiException(HttpStatus.CONFLICT, "이미 추천하거나 비추천한 글이에요.");
        }
        post.vote(type);   // 트랜잭션이 끝날 때 up_count / down_count가 UPDATE됨
        return toDetail(post, user);
    }

    private Post find(Long id) {
        return postRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "글을 찾을 수 없어요. 삭제됐을 수 있어요."));
    }

    private PostDetail toDetail(Post post, User viewer) {
        boolean admin = adminPolicy.isAdmin(viewer);
        List<CommentResponse> comments = post.getComments().stream()
                .map(c -> new CommentResponse(c.getId(), c.getAuthor().getNickname(), c.getContent(), c.getCreatedAt(),
                        viewer != null && (admin || c.getAuthor().getId().equals(viewer.getId()))))
                .toList();
        VoteType myVote = viewer == null ? null
                : voteRepository.findByPostAndUser(post, viewer).map(PostVote::getType).orElse(null);
        boolean mine = viewer != null && post.getAuthor().getId().equals(viewer.getId());
        return new PostDetail(post.getId(), post.getTitle(), post.getContent(), post.getAuthor().getNickname(),
                post.getUpCount(), post.getDownCount(), post.getUpCount() >= BEST_LIMIT, post.getCreatedAt(),
                comments, myVote, mine, mine || admin);
    }
}
