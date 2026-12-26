# ⚽ Lineup Maker API

> 우리 팀 라인업을 쿼터별로 짜고, 저장하고, 공유하는 서비스

아마추어 축구팀은 쿼터마다 뛰는 선수가 바뀝니다. Lineup Maker는 팀과 선수를 등록해 두고 1~4쿼터 라인업을 한 번에 만들 수 있는 서비스이고, 이 저장소는 그 백엔드 API입니다.

웹 프론트엔드는 [lineup-frontend](https://github.com/cmgjn1881/lineup-frontend)에 있습니다.

## 주요 기능

- **카카오 로그인**: 별도 가입 없이 카카오 계정으로 시작
- **팀·선수 관리**: 등번호와 포지션을 등록하고, 그날만 함께 뛰는 용병도 추가
- **쿼터별 라인업**: 쿼터마다 선수 위치와 심판을 따로 저장
- **경기 일정**: 라인업에 경기 일시, 장소, 상대 팀을 함께 기록
- **라인업 목록**: 미니 피치 썸네일과 작성한 쿼터 수를 무한 스크롤로 제공

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| **Backend** | <img alt="Java 17" src="https://img.shields.io/badge/Java_17-437291?style=for-the-badge&logo=openjdk&logoColor=white"> <img alt="Spring Boot 3.2" src="https://img.shields.io/badge/Spring_Boot_3.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white"> <img alt="Spring Security" src="https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white"> <img alt="Spring Data JPA" src="https://img.shields.io/badge/Spring_Data_JPA-6DB33F?style=for-the-badge&logo=spring&logoColor=white"> |
| **Database** | <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white"> <img alt="Supabase" src="https://img.shields.io/badge/Supabase-3FCF8E?style=for-the-badge&logo=supabase&logoColor=white"> <img alt="Redis" src="https://img.shields.io/badge/Redis-FF4438?style=for-the-badge&logo=redis&logoColor=white"> <img alt="Upstash" src="https://img.shields.io/badge/Upstash-00A877?style=for-the-badge&logo=upstash&logoColor=white"> |
| **인증** | <img alt="JWT" src="https://img.shields.io/badge/JWT-000000?style=for-the-badge&logo=jsonwebtokens&logoColor=white"> <img alt="Kakao Login" src="https://img.shields.io/badge/Kakao_Login-FFCD00?style=for-the-badge&logo=kakaotalk&logoColor=black"> |
| **배포** | <img alt="Docker" src="https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white"> <img alt="Render" src="https://img.shields.io/badge/Render-000000?style=for-the-badge&logo=render&logoColor=white"> |
| **문서 · 테스트** | <img alt="Swagger" src="https://img.shields.io/badge/Swagger-5B9A10?style=for-the-badge&logo=swagger&logoColor=white"> <img alt="JUnit 5" src="https://img.shields.io/badge/JUnit_5-25A162?style=for-the-badge&logo=junit5&logoColor=white"> |

## 시스템 구성

![웹과 앱이 API를 호출하고, API는 PostgreSQL, Redis, 카카오 API와 통신하는 구성도](docs/images/architecture.svg)

## 데이터 모델

![사용자, 팀, 선수, 라인업, 선수 배치, 쿼터별 심판 테이블의 관계도](docs/images/erd.svg)

주요 컬럼만 표시했습니다.

## 개발하면서 신경 쓴 점

**작은 서버에서도 안정적으로**

메모리 512MB, DB 커넥션 3개인 무료 서버에서 운영합니다. 카카오 API 호출을 DB 트랜잭션 밖으로 분리해, 카카오 응답이 늦어도 커넥션이 묶여 다른 요청까지 멈추지 않게 했습니다.

**쿼리 줄이기**

- 라인업 수정: 선수 44명 배치 기준으로 조회·삭제 쿼리를 약 90개에서 4개로 줄였습니다.
- 회원 탈퇴: 외래 키에 인덱스를 추가해 약 1.2초에서 9ms로 줄였습니다. (배치 88만 건, 로컬 측정)
- 라인업 목록: 썸네일과 쿼터 수를 한 번에 모아 조회해, 목록이 길어져도 쿼리 수가 늘지 않습니다.

**구버전 앱과의 호환**

앱은 사용자마다 업데이트 시점이 다릅니다. API를 바꿀 때는 기존 API를 남겨 두고, DB는 이전 코드와도 호환되는 변경을 먼저 적용한 뒤 새 코드를 배포합니다.

**이유를 알려 주는 오류 응답**

잘못된 요청에는 알맞은 상태 코드와 함께, 사용자에게 그대로 보여 줄 수 있는 메시지를 보냅니다.

## 실행

JDK 17, Docker, 그리고 환경 변수를 담은 `.env` 파일이 필요합니다.

```bash
docker compose up -d
./gradlew bootRun
```

서버가 뜨면 <http://localhost:8080/swagger-ui/index.html>에서 전체 API를 볼 수 있습니다.
