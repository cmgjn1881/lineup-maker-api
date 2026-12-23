package com.lineupmaker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// dev 프로필로 .env와 로컬 Docker(Postgres, Redis)를 사용한다. docker compose up 상태에서 실행할 것.
@SpringBootTest
@ActiveProfiles("dev")
class LineupMakerApplicationTests {

	@Test
	void contextLoads() {
	}

}
