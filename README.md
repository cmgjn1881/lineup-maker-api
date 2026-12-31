# ⚽ Lineup Maker API

> 우리 팀 라인업을 쿼터별로 짜고, 저장하고, 공유하는 서비스

아마추어 축구팀은 쿼터마다 뛰는 선수가 바뀝니다. Lineup Maker는 팀과 선수를 등록해 두고 1~4쿼터 라인업을 한 번에 만들 수 있는 서비스이고, 이 저장소는 그 백엔드 API입니다.

웹 프론트엔드는 [lineup-frontend](https://github.com/cmgjn1881/lineup-frontend)에 있습니다.

## 주요 기능

- **카카오·구글 로그인**: 별도 가입 없이 카카오나 구글 계정으로 시작
- **계정 연결·합치기**: 한 계정에 카카오와 구글을 함께 연결하고, 따로 만든 두 계정은 남길 팀을 골라 하나로 합침
- **팀·선수 관리**: 등번호와 포지션을 등록하고, 그날만 함께 뛰는 용병도 추가
- **쿼터별 라인업**: 쿼터마다 선수 위치와 심판을 따로 저장
- **경기 일정**: 라인업에 경기 일시, 장소, 상대 팀을 기록하고, 홈에는 가장 가까운 다가오는 경기를 표시
- **라인업 목록**: 미니 피치 썸네일과 작성한 쿼터 수를 무한 스크롤로 제공. 최근 수정순과 경기 날짜순(다가오는 경기 → 지난 경기)으로 정렬

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| **Backend** | <img alt="Java 17" src="https://img.shields.io/badge/Java_17-437291?style=for-the-badge&logo=openjdk&logoColor=white"> <img alt="Spring Boot 3.2" src="https://img.shields.io/badge/Spring_Boot_3.2-6DB33F?style=for-the-badge&logo=springboot&logoColor=white"> <img alt="Spring Security" src="https://img.shields.io/badge/Spring_Security-6DB33F?style=for-the-badge&logo=springsecurity&logoColor=white"> <img alt="Spring Data JPA" src="https://img.shields.io/badge/Spring_Data_JPA-6DB33F?style=for-the-badge&logo=spring&logoColor=white"> |
| **Database** | <img alt="PostgreSQL" src="https://img.shields.io/badge/PostgreSQL-4169E1?style=for-the-badge&logo=postgresql&logoColor=white"> <img alt="Supabase" src="https://img.shields.io/badge/Supabase-3FCF8E?style=for-the-badge&logo=supabase&logoColor=white"> <img alt="Redis" src="https://img.shields.io/badge/Redis-FF4438?style=for-the-badge&logo=redis&logoColor=white"> <img alt="Upstash" src="https://img.shields.io/badge/Upstash-00A877?style=for-the-badge&logo=upstash&logoColor=white"> |
| **인증** | <img alt="JWT" src="https://img.shields.io/badge/JWT-000000?style=for-the-badge&logo=jsonwebtokens&logoColor=white"> <img alt="Kakao Login" src="https://img.shields.io/badge/Kakao_Login-FFCD00?style=for-the-badge&logo=kakaotalk&logoColor=black"> <img alt="Google Sign-In" src="https://img.shields.io/badge/Google_Sign--In-4285F4?style=for-the-badge&logo=google&logoColor=white"> |
| **배포** | <img alt="Docker" src="https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white"> <img alt="Render" src="https://img.shields.io/badge/Render-000000?style=for-the-badge&logo=render&logoColor=white"> |
| **문서 · 테스트** | <img alt="Swagger" src="https://img.shields.io/badge/Swagger-5B9A10?style=for-the-badge&logo=swagger&logoColor=white"> <img alt="JUnit 5" src="https://img.shields.io/badge/JUnit_5-25A162?style=for-the-badge&logo=junit5&logoColor=white"> |

## 시스템 구성

![웹과 앱이 API를 호출하고, API는 PostgreSQL, Redis, 카카오 API, 구글과 통신하는 구성도](docs/images/architecture.svg)

- **PostgreSQL**: 사용자, 로그인 수단, 팀, 선수, 라인업
- **Redis**: Refresh Token, 로그아웃한 Access Token, 계정 합치기 진행 정보(10분)
- **카카오 API**: 로그인할 때 사용자 확인, 탈퇴할 때 연결 해제
- **구글**: 웹·앱이 받은 ID 토큰을 구글 공개키로 검증 (공개키는 캐시)

## 데이터 모델

![사용자, 로그인 수단, 팀, 선수, 라인업, 선수 배치, 쿼터별 심판 테이블의 관계도](docs/images/erd.svg)

주요 컬럼만 표시했습니다. 계정(`users`) 하나에 로그인 수단(`user_identity`)이 여러 개 붙고, 팀·라인업은 계정에 붙습니다. 그래서 카카오와 구글 중 어느 쪽으로 로그인해도 같은 팀을 봅니다.

## 개발하면서 신경 쓴 점

**작은 서버에서도 안정적으로**

메모리 512MB, DB 커넥션 3개인 무료 서버에서 운영합니다. 카카오·구글 호출을 DB 트랜잭션 밖으로 분리해, 외부 응답이 늦어도 커넥션이 묶여 다른 요청까지 멈추지 않게 했습니다. 커넥션 3개는 늘 열어 두어, 홈 화면처럼 API 여러 개를 동시에 부를 때 새 연결을 기다리지 않습니다.

**DB 왕복 줄이기**

서버(Render 싱가포르)와 DB(Supabase 서울) 사이를 한 번 오가는 데 약 75ms가 걸립니다. 그래서 응답 시간은 쿼리가 얼마나 무거운지보다 DB를 몇 번 오가는지에 좌우됩니다.

- 라인업 저장: 배치 ID가 IDENTITY라 JPA가 선수 배치를 한 줄씩 INSERT했습니다. JDBC 배치 INSERT와 `reWriteBatchedInserts`로 한 문장에 보내, 운영에서 수정이 약 5초에서 약 1초가 됐습니다. (선수 44명 배치 기준 DB 왕복 약 54번 → 약 8번)
- 라인업 목록: 썸네일과 작성한 쿼터 수를 쿼리 하나로 모으고 트랜잭션을 하나로 묶어, DB 왕복을 7번에서 4번으로 줄였습니다. 목록이 길어져도 쿼리 수가 늘지 않습니다.
- 라인업 상세·선수 목록: 함께 쓰는 데이터와 권한 조건을 한 쿼리로 읽어 각각 한 번씩 줄였습니다.
- 회원 탈퇴: 외래 키에 인덱스를 추가해 약 1.2초에서 9ms로 줄였습니다. (배치 88만 건, 로컬 측정)

**데이터 보호**

- 팀·선수·라인업의 권한 확인을 `TeamAccess` 한 곳에 모았습니다. 남의 팀에 대한 모든 요청이 거절되는지 테스트로 확인합니다.
- 계정 합치기는 서버가 발급한 일회용 토큰(10분)으로만 진행되고, 합쳐질 계정 행을 잠가 동시에 두 번 합쳐지지 않습니다.
- 서버만 DB에 접속하므로 Supabase의 모든 테이블에 RLS를 켜, Data API로는 데이터를 읽을 수 없게 했습니다.

**구버전 앱과의 호환**

앱은 사용자마다 업데이트 시점이 다릅니다. API를 바꿀 때는 기존 API를 사용 중단으로 표시해 남겨 두고, 앱의 강제 업데이트 최소 버전(Remote Config)이 새 API를 쓰는 버전 이상이 된 뒤에 지웁니다. DB는 이전 코드와도 호환되는 변경을 먼저 적용한 뒤 새 코드를 배포하고, 더 이상 쓰지 않는 코드는 운영 데이터를 확인한 뒤 정리합니다.

**이유를 알려 주는 오류 응답**

모든 오류는 `{status, message}` 형태로, 사용자에게 그대로 보여 줄 수 있는 메시지를 담습니다. 상태 코드는 메시지 글자가 아니라 예외 종류로 정합니다.

| 코드 | 상황 |
|---|---|
| 400 | 입력값 오류, 개수 제한 초과 |
| 401 | 토큰이 없거나 만료됨 |
| 403 | 남의 팀·선수·라인업 |
| 404 | 없는 팀·선수·라인업 |
| 503 | 카카오·구글 서버 응답 지연 |

## 실행

JDK 17, Docker, 그리고 프로젝트 루트에 환경 변수를 담은 `.env` 파일이 필요합니다.

| 구분 | 환경 변수 |
|---|---|
| DB | `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `POSTGRES_DB`(로컬 Docker DB 이름) |
| Redis | `SPRING_REDIS_HOST`, `SPRING_REDIS_PORT`, `SPRING_REDIS_PASSWORD`, `SPRING_REDIS_SSL_ENABLED` |
| JWT | `JWT_SECRET_KEY`, `JWT_EXPIRATION_SECONDS`, `JWT_REFRESH_EXPIRATION_SECONDS` |
| 카카오 | `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `KAKAO_ADMIN_KEY` |
| 구글 | `GOOGLE_CLIENT_IDS` (웹 Client ID, 쉼표로 여러 개) |
| 기타 | `HEALTH_SECRET_TOKEN` |

```bash
docker compose up -d   # 로컬 PostgreSQL·Redis
./gradlew bootRun      # 프로필을 지정하지 않으면 dev로 실행
./gradlew test         # 로컬 PostgreSQL·Redis가 켜져 있어야 전부 통과
```

서버가 뜨면 <http://localhost:8080/swagger-ui/index.html>에서 전체 API를 볼 수 있습니다.

로컬 DB는 처음 띄울 때 운영과 같은 스키마(`docker/postgres/init/01_schema.sql`)로 만들어집니다. 스키마를 바꿀 때는 `docs/migrations`에 SQL을 추가해 운영 DB에 먼저 실행하고, `01_schema.sql`도 함께 고칩니다.
