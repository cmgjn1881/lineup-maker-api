package com.lineupmaker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// 로그인은 JWT 필터만 쓴다. UserDetailsService가 없으면 Spring Boot가 임시 비밀번호 사용자를 만들고 로그에 남기므로 끈다.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class LineupMakerApplication {

	public static void main(String[] args) {
		SpringApplication.run(LineupMakerApplication.class, args);
	}

}
