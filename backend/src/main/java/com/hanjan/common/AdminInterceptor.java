package com.hanjan.common;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import com.hanjan.user.AuthInterceptor;
import com.hanjan.user.AuthService;
import com.hanjan.user.User;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 관리자 확인 인터셉터 (/api/admin/** 에만 적용, AuthInterceptor 다음에 실행)
 *
 * 관리자 API마다 확인 코드를 넣다가 빠뜨리는 일이 없도록 URL 단위로 한 번에 막는다.
 *  - 로그인 안 함 / 토큰 만료 → 401
 *  - 로그인했지만 관리자가 아님 → 403
 * 여기서 던진 ApiException도 GlobalExceptionHandler가 받아 { "message": "..." } 형태로 응답한다.
 */
@Component
public class AdminInterceptor implements HandlerInterceptor {

    private final AdminPolicy adminPolicy;

    public AdminInterceptor(AdminPolicy adminPolicy) {
        this.adminPolicy = adminPolicy;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;   // CORS 사전 요청 등
        }
        User user = (User) request.getAttribute(AuthInterceptor.LOGIN_USER);
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    AuthService.hasBearer(request.getHeader("Authorization"))
                            ? "로그인이 만료됐어요. 다시 로그인하세요."
                            : "로그인이 필요해요.");
        }
        adminPolicy.requireAdmin(user);   // 관리자가 아니면 403
        return true;
    }
}
