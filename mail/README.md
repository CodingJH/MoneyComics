# 머니코믹스 메일

메일을 읽고 쓰는 웹메일입니다. 홈페이지와 따로 실행되며 **이 PC에서만** 열립니다.

| 폴더 | 내용 |
|---|---|
| `backend` | Java 21, Spring Boot 4, spring-boot-starter-mail (8090) |
| `frontend` | Next.js 16, React 19, TypeScript, CSS Modules (3001) |

메일 원본은 메일 서버에 있고 IMAP으로 바로 읽습니다. 따로 저장하지 않으므로 DB가 필요 없습니다.

## 실행

`start.cmd`를 두 번 클릭하면 http://127.0.0.1:3001 이 열립니다. 처음 한 번만 `mail-spring` 창에서 메일 계정을 입력합니다. 계정은 여러 개 등록할 수 있습니다.

| 하고 싶은 일 | 명령 |
|---|---|
| 켜기 | `.\mail\start.cmd` |
| 계정 다시 입력 (mail-spring 창을 닫은 뒤) | `.\mail\start.cmd reset` |
| 테스트를 통과해야 켜기 | `.\mail\start.cmd test` |

비밀번호는 `mail/account/secrets.xml`에 Windows 암호화로 저장됩니다. 이 PC의 같은 Windows 계정에서만 풀리고, Git에는 올라가지 않습니다.

## 메일 계정

주소만 입력하면 서버는 자동으로 정해집니다.

| 주소 | 서버 | 준비할 것 |
|---|---|---|
| naver.com | 네이버 | 메일 환경설정에서 IMAP/SMTP 사용. 2단계 인증을 쓰면 앱 비밀번호 |
| gmail.com | Gmail | 앱 비밀번호 |
| daum.net, hanmail.net | 다음 | 메일 설정에서 IMAP/SMTP 사용, 앱 비밀번호 |
| 그 밖 (moneycomics.com) | Purelymail | Purelymail 가입과 아래 도메인 설정. 2단계 인증을 쓰면 앱 비밀번호 |

**새 메일**: 메일 서버가 도착을 바로 알려 주는 기능(IMAP IDLE)을 써서 몇 초 안에 목록에 나타납니다. 지원하지 않는 서버는 1분마다 확인합니다.

**SMTP 릴레이**: 계정을 입력할 때 릴레이 서버를 적으면 받기는 그대로 두고 보내기만 그 서버를 거칩니다. 비워 두면 위 서버로 보냅니다.

**로그인에 실패하면**: 틀린 로그인을 계속 보내면 메일 회사가 계정을 막을 수 있습니다. 그래서 1분 간격으로 3번까지만 자동으로 접속하고 멈춥니다. 그 뒤에는 화면의 **다시 시도**를 눌러야 접속하며, 1분에 한 번만 누를 수 있습니다. 백엔드를 다시 켜면 횟수는 처음부터 셉니다.

## 스팸함에 가지 않게 하기

**moneycomics.com 도메인 설정** (DNS 관리 화면에서 등록)

| 종류 | 이름 | 값 |
|---|---|---|
| TXT | `@` | `purelymail_ownership_proof=...` (Purelymail 화면에 나오는 값) |
| MX | `@` | `mailserver.purelymail.com` (우선순위 50) |
| TXT | `@` | `v=spf1 include:_spf.purelymail.com ~all` |
| CNAME | `purelymail1._domainkey` | `key1.dkimroot.purelymail.com` |
| CNAME | `purelymail2._domainkey` | `key2.dkimroot.purelymail.com` |
| CNAME | `purelymail3._domainkey` | `key3.dkimroot.purelymail.com` |
| CNAME | `_dmarc` | `dmarcroot.purelymail.com` |

- 등록한 뒤 Purelymail의 Domains 화면에서 **Save**를 눌러야 합니다. 누르지 않으면 발송이 503 오류로 막힙니다.
- SPF는 하나만 있어야 합니다. 릴레이를 쓰면 그 회사의 `include:`를 같은 줄에 더합니다.
- 릴레이를 쓰면 `_dmarc`에 위 CNAME 대신 TXT `v=DMARC1; p=none`을 먼저 등록합니다. Purelymail 기본 정책은 거부(`p=reject`)라서, 릴레이의 도메인 서명(DKIM)이 확인되기 전에는 보낸 메일이 거부될 수 있습니다.
- 왼쪽 메뉴의 **도메인 점검**에서 등록 상태를 확인합니다. 그다음 네이버와 다음 주소로 시험 메일을 보내 받은편지함에 들어가는지 봅니다.

**프로그램이 하는 일**: 글자 본문과 HTML 본문을 함께 보내기, 보내는 도메인으로 된 Message-ID, 답장 연결 헤더, PC 이름 노출 방지, 한 번에 50명 제한.

## 보안

- 로그인 화면이 없습니다. 그래서 이 PC에서만 접속되고, 다른 웹사이트가 보낸 요청은 거부합니다. 외부에 공개하려면 로그인부터 만들어야 합니다.
- 받은 메일의 스크립트는 실행하지 않고, 외부 그림은 `그림 보기`를 누르기 전까지 불러오지 않습니다.

## 테스트

`FakeMailServer`가 가짜 IMAP/SMTP 서버를 띄워 실제 계정 없이 전체 흐름을 확인합니다. 메일이 외부로 나가지 않습니다.
