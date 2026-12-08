package com.hanjan.user;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.hanjan.common.ApiException;

/**
 * @CurrentUser 파라미터에 로그인한 회원을 넣는다.
 *
 * 토큰 검증은 AuthInterceptor가 먼저 해서 요청에 회원을 담아 두므로, 여기서는 꺼내기만 한다.
 * (인터셉터가 적용되지 않은 경로라면 여기서 직접 검증)
 *  - @CurrentUser            : 로그인 필수, 없으면 401
 *  - @CurrentUser(required = false) : 비회원도 허용, 없으면 null
 */
@Component
public class CurrentUserResolver implements HandlerMethodArgumentResolver {

    private final AuthService authService;

    public CurrentUserResolver(AuthService authService) {
        this.authService = authService;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUser.class) && User.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        CurrentUser annotation = parameter.getParameterAnnotation(CurrentUser.class);
        String authorization = webRequest.getHeader("Authorization");

        User user;
        if (Boolean.TRUE.equals(webRequest.getAttribute(AuthInterceptor.AUTH_CHECKED, RequestAttributes.SCOPE_REQUEST))) {
            // AuthInterceptor가 이미 검증해서 담아 둔 회원 (없으면 비회원)
            user = (User) webRequest.getAttribute(AuthInterceptor.LOGIN_USER, RequestAttributes.SCOPE_REQUEST);
        } else {
            user = authService.findByAuthorization(authorization).orElse(null);
        }

        if (user == null && annotation != null && annotation.required()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, AuthService.hasBearer(authorization)
                    ? "로그인이 만료됐어요. 다시 로그인하세요."
                    : "로그인이 필요해요.");
        }
        return user;
    }
}
