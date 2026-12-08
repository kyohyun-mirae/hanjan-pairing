package com.hanjan.user;

import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 로그인 확인 인터셉터 (/api/** 전체에 적용)
 *
 * 컨트롤러가 실행되기 전에 Authorization: Bearer {JWT} 헤더를 한 번만 검증하고,
 * 찾은 회원을 요청(request)에 담아 둔다. 여기서는 막지 않고 통과만 시킨다.
 *  - 로그인이 꼭 필요한지는 API마다 다르기 때문 (예: 글 목록은 비회원도 가능)
 *  - 꼭 필요한 API는 @CurrentUser 리졸버가, 관리자 API는 AdminInterceptor가 막는다.
 *
 * 요청 흐름: AuthInterceptor(검증·저장) → AdminInterceptor(/api/admin/** 관리자 확인)
 *          → CurrentUserResolver(저장된 회원을 @CurrentUser 파라미터에 넣기) → 컨트롤러
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    /** 요청에 담아 두는 로그인 회원 (없으면 비회원 또는 토큰 만료) */
    public static final String LOGIN_USER = "hanjan.loginUser";
    /** 이 요청에서 이미 토큰 검증을 했는지 표시 (리졸버가 다시 검증하지 않도록) */
    public static final String AUTH_CHECKED = "hanjan.authChecked";

    private final AuthService authService;

    public AuthInterceptor(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 컨트롤러 메서드로 가는 요청만 처리 (CORS 사전 요청 등은 그대로 통과)
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        authService.findByAuthorization(request.getHeader("Authorization"))
                .ifPresent(user -> request.setAttribute(LOGIN_USER, user));
        request.setAttribute(AUTH_CHECKED, Boolean.TRUE);
        return true;
    }
}
