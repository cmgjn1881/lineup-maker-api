package com.lineupmaker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// dev 프로필로 .env와 로컬 Docker(Postgres, Redis)를 사용한다. docker compose up 상태에서 실행할 것.
// 운영은 lazy-initialization이라 빈 생성 오류가 첫 요청 때에야 드러난다. 테스트에서는 모든 빈을 미리 만들어 잡아낸다.
@SpringBootTest(properties = "spring.main.lazy-initialization=false")
@ActiveProfiles("dev")
class LineupMakerApplicationTests {

	@Test
	void contextLoads() {
	}

}
