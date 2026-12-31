package com.lineupmaker.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class CorsWebConfig implements WebMvcConfigurer {

    // 웹 프론트 주소: 로컬 개발, Vercel 운영, Vercel develop 브랜치 미리보기
    private static final List<String> ALLOWED_ORIGINS = List.of(
            "http://localhost:5173",
            "https://lineup-frontend-nine.vercel.app",
            "https://lineup-frontend-git-develop-cmgjn1881s-projects.vercel.app"
    );

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**") // 모든 경로에 대해 적용
                .allowedOrigins(ALLOWED_ORIGINS.toArray(new String[0]))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH") // 모든 필요한 메서드 허용
                .allowedHeaders("*") // Authorization 헤더 포함
                // 쿠키를 쓰지 않고 토큰을 Authorization 헤더로 보내므로 allowCredentials는 필요 없다
                .maxAge(3600); // 1시간 캐시
    }
}
