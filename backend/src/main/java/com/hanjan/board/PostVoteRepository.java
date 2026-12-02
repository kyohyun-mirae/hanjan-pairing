package com.hanjan.board;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hanjan.user.User;

public interface PostVoteRepository extends JpaRepository<PostVote, Long> {

    Optional<PostVote> findByPostAndUser(Post post, User user);

    boolean existsByPostAndUser(Post post, User user);
}
