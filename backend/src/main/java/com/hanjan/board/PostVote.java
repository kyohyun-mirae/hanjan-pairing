package com.hanjan.board;

import java.time.LocalDateTime;

import com.hanjan.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 추천·비추천 기록 → post_vote 테이블.
 * UNIQUE(post_id, user_id)로 한 회원이 한 글에 한 번만 누를 수 있게 DB에서도 막음
 */
@Entity
@Table(name = "post_vote", uniqueConstraints = @UniqueConstraint(columnNames = {"post_id", "user_id"}))
public class PostVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id")
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "vote_type", nullable = false, length = 10)
    private VoteType type;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected PostVote() {}

    public PostVote(Post post, User user, VoteType type) {
        this.post = post;
        this.user = user;
        this.type = type;
        this.createdAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public Post getPost() { return post; }
    public User getUser() { return user; }
    public VoteType getType() { return type; }
}
