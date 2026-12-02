package com.hanjan.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/** users 테이블. 메서드 이름만으로 Spring Data JPA가 SQL을 만들어 줌 */
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByLoginId(String loginId);

    boolean existsByLoginId(String loginId);

    boolean existsByNickname(String nickname);
}
