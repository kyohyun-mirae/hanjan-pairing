package com.hanjan.board;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.hanjan.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

/**
 * 게시글 → post 테이블 (작성자는 users 테이블과 N:1)
 * 글을 지우면 댓글(post_comment)과 추천 기록(post_vote)도 같이 지워짐
 */
@Entity
@Table(name = "post")
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 60)
    private String title;

    @Column(nullable = false, length = 3000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id")
    private User author;

    @Column(nullable = false)
    private int upCount;

    @Column(nullable = false)
    private int downCount;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Comment> comments = new ArrayList<>();

    @OneToMany(mappedBy = "post", cascade = CascadeType.REMOVE)
    private List<PostVote> votes = new ArrayList<>();

    protected Post() {}

    public Post(String title, String content, User author) {
        this.title = title;
        this.content = content;
        this.author = author;
        this.createdAt = LocalDateTime.now();
    }

    public void vote(VoteType type) {
        if (type == VoteType.UP) upCount++;
        else downCount++;
    }

    /** 시연용 시드 데이터에서만 사용 (추천 기록 없이 숫자만 맞춤) */
    public void seedCounts(int up, int down) {
        this.upCount = up;
        this.downCount = down;
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public User getAuthor() { return author; }
    public int getUpCount() { return upCount; }
    public int getDownCount() { return downCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<Comment> getComments() { return comments; }
}
