# 머니코믹스 홈페이지

유튜브 채널 [머니코믹스](https://www.youtube.com/@moneymoneycomics)를 소개하는 반응형 웹사이트입니다. 채널의 영상, 쇼츠, 라이브를 자동으로 가져와 사이트 안에서 바로 재생합니다.

| 폴더 | 내용 |
|---|---|
| `backend` | Java 21, Spring Boot 4, MyBatis, Oracle |
| `frontend` | Next.js 16, React 19, TypeScript, CSS Modules |
| `db` | DB 사용자 생성 스크립트 |

## 실행

JDK 21, Node.js, Oracle(FREEPDB1)이 필요합니다. 처음 한 번은 SYS로 DB 사용자를 만듭니다.

```powershell
sqlplus / as sysdba "@db/create_app_user.sql"
```

그다음부터는 이 파일 하나로 프런트(3000)와 백엔드(8080)를 함께 켭니다. 탐색기에서 두 번 클릭해도 됩니다.

```powershell
.\start.cmd
```

`spring` 창(백엔드)이 먼저 켜지고, 준비가 끝나면 `next` 창(프런트)과 브라우저가 열립니다. DB 비밀번호는 처음 한 번만 `spring` 창에 입력합니다. 끌 때는 두 창을 닫습니다. 이미 켜져 있는 서버는 그대로 둡니다. 따로 켜려면 터미널 두 개에서 `.\backend\run-oracle.cmd`, `.\frontend\run-next.cmd` 순서로 실행합니다. 이 방법은 새 창을 띄우지 않습니다.

http://localhost:3000 으로 접속합니다. 주소 설정을 바꾸려면 `frontend/.env.example`을 `.env.local`로 복사해 고칩니다.

- DB 비밀번호와 YouTube API 키는 처음 한 번만 묻습니다. 키는 없으면 Enter로 넘어갑니다.
- 입력한 값은 프로젝트 폴더의 `secrets.xml`에 Windows 암호화로 저장되어(Git에는 올라가지 않음) 이 PC의 같은 Windows 계정에서만 풀립니다.
- 비밀번호가 바뀌었거나 API 키를 넣으려면 `.\start.cmd reset`으로 다시 입력합니다.
- `.\backend\run-oracle.cmd test`는 Oracle 테스트까지 모두 통과해야 서버를 켭니다.
- DB 없이 화면만 볼 때는 `SPRING_PROFILES_ACTIVE=json`으로 실행합니다.

## 유튜브 갱신

백엔드를 켤 때 한 번, 그 뒤 1시간마다 갱신합니다. 실패해도 저장된 데이터로 계속 동작합니다.

| | 키 없음 (공개 RSS) | 키 있음 (YouTube Data API v3) |
|---|---|---|
| 영상 | 유형별·프로그램별 최신 15개와 인기 15개. 계속 쌓임 | 채널 전체 |
| 조회수 | 목록에 있는 영상만 갱신 | 전체 갱신 |
| 영상 길이, 구독자 수 | 없음 | 있음 |

영상, 쇼츠, 라이브, 인기 목록은 유튜브가 채널마다 만드는 자동 재생목록(`UULF`, `UUSH`, `UULV`, `UULP`)에서 읽습니다. 유튜브가 공식 문서로 보장하는 기능은 아닙니다.

## 화면과 API

| 화면 | 내용 |
|---|---|
| `/` | 최신 영상 바로 재생, 새 영상, 쇼츠, 프로그램, 인기, 라이브, 제휴 문의 |
| `/videos?q=&type=&program=&sort=&page=` | 검색, 유형(video, shorts, live), 프로그램, 정렬(popular), 페이지 |
| `/videos/{id}` | 재생, 설명, 다음에 볼 영상 |

| API | 내용 |
|---|---|
| `GET /api/channel` | 채널 정보 |
| `GET /api/programs` | 프로그램(재생목록)과 대표 영상 |
| `GET /api/videos?q=&type=&program=&sort=&page=&size=` | 영상 목록 |
| `GET /api/videos/{id}` | 영상 하나 |
| `GET /api/videos/{id}/related` | 함께 볼 영상 |

## SQL

| 파일 (`backend/src/main/resources`) | 내용 |
|---|---|
| `mapper/ContentMapper.xml` | 조회·저장 SQL |
| `db/schema.sql` | 테이블 정의. 시작할 때마다 실행되며 없는 것만 만듦 |
| `data/content.json` | 빈 DB의 초기 데이터 |

## 오픈소스

Spring Boot, Next.js, React, Oracle 외의 오픈소스는 승인받은 것만 씁니다. 현재 승인: TypeScript(타입 정의 포함), MyBatis(Spring Boot Starter).
