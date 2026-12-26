# 머니코믹스 홈페이지

유튜브 채널 [머니코믹스](https://www.youtube.com/@moneymoneycomics)를 소개하는 반응형 웹사이트입니다.

| 폴더 | 내용 |
|---|---|
| `backend` | Java 21, Spring Boot 4 REST API (Maven Wrapper) |
| `frontend` | Next.js 16, React 19, TypeScript, CSS Modules |

## 실행

JDK 21과 Node.js가 필요합니다. 터미널 두 개에서 각각 실행합니다. 백엔드는 시작할 때 DB 비밀번호를 묻습니다 (처음이면 아래 Oracle 연결부터).

```powershell
.\backend\run-oracle.cmd
```

```powershell
cd frontend; npm.cmd install; npm.cmd run dev
```

http://localhost:3000 으로 접속합니다. API 주소가 다르면 `frontend/.env.example`을 `.env.local`로 복사해 바꿉니다.

## 화면과 API

| 화면 | 내용 |
|---|---|
| `/` | 히어로, 채널 소개, 프로그램, 최신 영상, 쇼츠, 제휴 문의 |
| `/videos?q=&type=` | 영상 검색과 유형(video, shorts, live) 필터 |

| API | 내용 |
|---|---|
| `GET /api/channel` | 채널 정보 |
| `GET /api/programs` | 프로그램(재생목록) |
| `GET /api/videos?q=&type=` | 영상 목록 (VIDEO, SHORTS, LIVE) |

## 데이터

`backend/src/main/resources/data/content.json`은 2026-12-26에 공개 채널 페이지와 RSS에서 가져온 값입니다.
기본은 Oracle이며, 이 파일은 빈 DB의 초기 데이터로 쓰입니다. DB 없이 화면만 볼 때는 `SPRING_PROFILES_ACTIVE=json`으로 실행합니다.

## Oracle 연결 (MyBatis)

1. `moneycomics` 폴더에서 SYS로 사용자를 만듭니다. 비밀번호는 실행 중에 입력합니다.
   ```powershell
   sqlplus / as sysdba "@db/create_app_user.sql"
   ```
2. 위 백엔드 실행 명령을 쓰고 같은 비밀번호를 입력합니다.

처음 시작할 때 테이블을 만들고, 비어 있으면 `content.json` 내용을 넣습니다.

| 파일 (`backend/src/main/resources`) | 내용 |
|---|---|
| `mapper/ContentMapper.xml` | 조회·등록 SQL |
| `db/schema.sql` | 테이블 정의 |

`MONEYCOMICS_DB_PASSWORD`가 있을 때 `.\mvnw.cmd test`를 실행하면 실제 Oracle 테스트도 함께 돕니다.

## 오픈소스

Spring Boot, Next.js, React, Oracle 외의 오픈소스는 승인받은 것만 씁니다. 현재 승인: TypeScript(타입 정의 포함), MyBatis(Spring Boot Starter).
