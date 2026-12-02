package com.hanjan.user;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터에 붙이면 로그인한 회원(User)을 넣어 준다.
 * required = true(기본): 로그인 안 했으면 401 → 게시판 글쓰기·댓글·추천처럼 회원 전용 기능
 * required = false: 비회원이면 null → 글 읽기처럼 누구나 되는 기능
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUser {
    boolean required() default true;
}
