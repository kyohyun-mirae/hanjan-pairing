package com.hanjan.common;

import java.io.IOException;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * 배포할 때 React 화면을 Spring Boot가 같이 보여주기 위한 설정 (Dockerfile이 화면을 static 폴더에 넣음)
 *  - 실제 파일(/assets/index-xxx.js 등)이 있으면 그 파일을 줌
 *  - /board, /cocktail처럼 화면 주소로 바로 들어오거나 새로고침하면 index.html을 줌 → React Router가 처리
 *  - /api/** 는 컨트롤러가 먼저 처리하고, 없는 API 주소는 index.html 대신 404
 * 개발할 때는 static 폴더가 비어 있어서 아무 영향 없음 (화면은 Vite 개발 서버가 보여줌)
 */
@Configuration
public class SpaConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String resourcePath, Resource location) throws IOException {
                        Resource requested = location.createRelative(resourcePath);
                        if (requested.exists() && requested.isReadable()) {
                            return requested;
                        }
                        if (resourcePath.startsWith("api/") || resourcePath.startsWith("h2-console")) {
                            return null;
                        }
                        Resource index = location.createRelative("index.html");
                        return index.exists() && index.isReadable() ? index : null;
                    }
                });
    }
}
