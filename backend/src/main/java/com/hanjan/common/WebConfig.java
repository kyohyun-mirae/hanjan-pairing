package com.hanjan.common;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.hanjan.user.AuthInterceptor;
import com.hanjan.user.CurrentUserResolver;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final CurrentUserResolver currentUserResolver;
    private final AuthInterceptor authInterceptor;
    private final AdminInterceptor adminInterceptor;
    private final String allowedOrigin;

    public WebConfig(CurrentUserResolver currentUserResolver,
                     AuthInterceptor authInterceptor,
                     AdminInterceptor adminInterceptor,
                     @Value("${app.cors.allowed-origin}") String allowedOrigin) {
        this.currentUserResolver = currentUserResolver;
        this.authInterceptor = authInterceptor;
        this.adminInterceptor = adminInterceptor;
        this.allowedOrigin = allowedOrigin;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // Vite 프록시를 쓰면 필요 없지만, 프론트를 따로 띄워 직접 호출할 때를 위해 열어 둠
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigin)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
    }

    /**
     * 인터셉터: 컨트롤러 실행 전에 공통 처리
     *  1) AuthInterceptor  : /api/** 전체 — 토큰을 한 번 검증하고 로그인 회원을 요청에 담아 둠 (막지는 않음)
     *  2) AdminInterceptor : /api/admin/** — 관리자가 아니면 401/403으로 막음
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .order(1);
        registry.addInterceptor(adminInterceptor)
                .addPathPatterns("/api/admin/**")
                .order(2);
    }

    /** @CurrentUser User user 파라미터에 로그인 회원을 넣어 주는 리졸버 */
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentUserResolver);
    }
}
