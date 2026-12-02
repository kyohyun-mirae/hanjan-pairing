package com.hanjan.user;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.hanjan.common.ApiException;

/** Authorization: Bearer {JWT} 헤더로 회원을 찾아 @CurrentUser 파라미터에 넣는다. */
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
        User user = authService.findByAuthorization(authorization).orElse(null);
        if (user == null && annotation != null && annotation.required()) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, AuthService.hasBearer(authorization)
                    ? "로그인이 만료됐어요. 다시 로그인하세요."
                    : "로그인이 필요해요.");
        }
        return user;
    }
}
