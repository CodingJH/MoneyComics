# 머니코믹스 홈페이지

유튜브 채널 [머니코믹스](https://www.youtube.com/@moneymoneycomics)를 소개하는 반응형 웹사이트입니다. 채널의 영상, 쇼츠, 라이브를 자동으로 가져와 사이트 안에서 바로 재생합니다.

| 폴더 | 내용 |
|---|---|
| `backend` | Java 21, Spring Boot 4, MyBatis, Oracle |
| `frontend` | Next.js 16, React 19, TypeScript, CSS Modules |
| `db` | DB 사용자 생성 스크립트 |
| `mail` | 웹메일. 따로 실행합니다. [설명](mail/README.md) |

## 실행

JDK 21, Node.js, Oracle(FREEPDB1)이 필요합니다. 처음 한 번은 SYS로 DB 사용자를 만듭니다.

```powershell
sqlplus / as sysdba "@db/create_app_user.sql"
```

그다음부터는 `start.cmd`를 두 번 클릭합니다.

1. `spring` 창(백엔드, 8080)이 켜집니다. 처음 한 번만 DB 비밀번호와 YouTube API 키를 입력합니다. 키는 없으면 Enter로 넘어갑니다.
2. 백엔드가 준비되면 `next` 창(프런트, 3000)이 켜집니다.
3. 브라우저에 http://localhost:3000 이 열립니다. 끌 때는 두 창을 닫습니다.

| 하고 싶은 일 | 명령 |
|---|---|
| 둘 다 켜기 | `.\start.cmd` |
| 비밀번호나 API 키 다시 입력 (spring 창을 닫은 뒤) | `.\start.cmd reset` |
| 테스트를 통과해야 켜기 | `.\start.cmd test` |
| 새 창 없이 백엔드만 켜기 | `.\backend\run-spring.cmd` |
| 새 창 없이 프런트만 켜기 (백엔드 다음에) | `.\frontend\run-next.cmd` |

- 비밀번호와 키는 `db/secrets.xml`에 Windows 암호화로 저장됩니다. 이 PC의 같은 Windows 계정에서만 풀리고, Git에는 올라가지 않습니다.
- 주소 설정을 바꾸려면 `frontend/.env.example`을 `.env.local`로 복사해 고칩니다.
- DB 없이 화면만 볼 때는 환경 변수 `SPRING_PROFILES_ACTIVE=json`으로 백엔드를 실행합니다.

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
| `/` | 최신 영상(그 자리에서 재생), 새 영상, 쇼츠, 프로그램(모두 재생), 인기, 라이브, 제휴 문의 |
| `/videos?q=&type=&program=&sort=&page=` | 검색, 유형(video, shorts, live), 프로그램, 정렬(popular), 페이지 |
| `/videos/{id}` | 재생(크게 보기: T, 보던 곳부터 이어 보기), 설명(시간을 누르면 그 장면으로 이동), 다음 영상 자동 재생 |
| `/videos/{id}?list={재생목록 ID}` | 프로그램을 재생목록으로 이어 보기 |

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

Spring Boot, Next.js, React, Oracle 외의 오픈소스는 승인받은 것만 씁니다. 현재 승인: TypeScript(타입 정의 포함), MyBatis(Spring Boot Starter), Jakarta Mail(spring-boot-starter-mail, `mail`에서만 사용).
