# 한잔페어링

술·안주 페어링 AI 추천 + 칵테일 + 조합 게시판 + 더치페이
React(Vite) + Spring Boot 백엔드 실습 프로젝트 · 추교현, 장동우

```
hanjan-pairing/
├─ backend/    Spring Boot 3.3 (Java 17, Gradle)  → http://localhost:8080
└─ frontend/   React 18 + Vite + React Router + axios → http://localhost:5173
```

## 실행 방법

### 1. 백엔드
VS Code 터미널에서:
```bash
cd backend
.\gradlew.bat bootRun      # Mac/Linux: ./gradlew bootRun
```
`Started HanjanApplication`이 뜨면 준비 완료예요. 최상위 폴더의 `start.bat`을 더블클릭하면 백엔드와 프론트엔드가 창 두 개로 같이 켜져요.

### AI(GPT) 키 설정 — `backend/.env`
`backend/.env` 파일을 열고 키를 넣은 뒤 백엔드를 다시 켜세요. 따옴표 없이, `=` 앞뒤 띄어쓰기 없이 써요.
```
OPENAI_API_KEY=sk-발급받은-키
OPENAI_MODEL=gpt-6-luna
OPENAI_REASONING_EFFORT=low
```
- 키 발급: https://platform.openai.com/api-keys
- `.env`는 `.gitignore`에 들어 있어서 깃에 안 올라가요. 팀원에게는 `.env.example`을 복사해서 쓰라고 하면 돼요.
- 키가 없으면 AI 대신 기본 조합(`seed-pairings.json`)을 보여주고, 기본 조합도 없는 항목은 "AI 키가 설정되지 않았어요"라고 안내해요.
- 백엔드 시작 로그에 `AI 설정: 모델 gpt-6-luna, API 키 설정됨`이 보이면 제대로 읽힌 거예요.

### 로그인 토큰(JWT) 비밀키 — `backend/.env`
```
JWT_SECRET=영문-숫자-32자-이상-아무-문자열
```
- 비워 두면 개발용 기본 키를 써요. 발표·배포할 때는 꼭 바꾸세요 (이 키를 알면 토큰을 위조할 수 있어요)
- 32자보다 짧으면 서버가 켜지지 않고 `JWT_SECRET은 영문 32자 이상이어야 해요`라고 알려줘요

### 관리자 가입 코드 — `backend/.env`
```
ADMIN_SIGNUP_CODE=팀만-아는-코드
```
- 회원가입 화면의 "관리자 코드 (선택)" 칸에 이 코드를 넣으면 관리자로 가입돼요 (관리자 메뉴 사용 가능)
- 코드를 틀리게 넣으면 가입이 막히고, 비워 두면 일반 회원으로 가입돼요
- `ADMIN_SIGNUP_CODE`를 비워 두면 관리자 가입은 막히고, 기존 시연용 관리자 `dongdong`만 관리자예요

### 2. 프론트엔드
```bash
cd frontend
npm install
npm run dev
```
브라우저에서 http://localhost:5173 을 열어요. `/api` 요청은 Vite 프록시가 8080으로 넘겨요.

테스트 계정: `dongdong` / `password1` (**관리자**), `spicy` / `password1`

## 화면과 API

| 화면 | 기능 | API |
|---|---|---|
| 한잔페어링 | 술·안주 목록에서 고르면 반대쪽 목록 안에서 추천 | `GET /api/drinks`, `GET /api/foods`, `POST /api/pairings/recommend` |
| | 좋아요, 인기 조합 | `POST /api/pairings/likes`, `GET /api/pairings/ranking` |
| | 지난 AI 추천 기록 (다시 추천으로 바뀐 것 포함) | `GET /api/pairings/history?kind=DRINK&subject=소주` |
| 칵테일 | 칵테일 고르기 / 재료로 찾기, 레시피, 어울리는 안주 | `GET /api/cocktails`, `POST /api/pairings/recommend` (kind = COCKTAIL) |
| 게시판 | 읽기는 누구나, 글쓰기·댓글·추천은 회원만, 삭제는 본인 또는 관리자. 목록은 페이징(한 페이지 10개) | `GET /api/posts?filter=all&page=0&size=10`, `POST /api/posts`, `GET/DELETE /api/posts/{id}`, `POST /api/posts/{id}/comments`, `DELETE /api/posts/{id}/comments/{commentId}`, `POST /api/posts/{id}/votes` |
| 더치페이 | 차수마다 계산한 사람·참석자가 달라도 최소 송금으로 정리 | `POST /api/settlements/calculate` |
| 회원 | 회원가입·로그인·로그아웃 | `POST /api/auth/signup`, `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/logout` |
| 관리자 | AI 프롬프트 수정·테스트, 저장된 추천 비우기, 게시물 삭제, 칵테일 API 받아 오기 | `GET/PUT /api/admin/prompt`, `POST /api/admin/prompt/test`, `POST /api/admin/prompt/reset`, `GET/DELETE /api/admin/pairings`, `GET /api/admin/cocktails/status`, `POST /api/admin/cocktails/refresh`, `POST /api/admin/cocktails/import?letters=a,b` |

에러 응답은 모두 `{ "message": "..." }` 형식이라 화면에 그대로 보여줘요.

### 게시판 페이징
- `GET /api/posts?filter=all|best&page=0&size=10` (page는 0부터, size 최대 50)
- 응답: `{ content: [글...], page, size, totalElements(전체 글 수), totalPages, last }` (`common/PageResponse`)
- 서버는 Spring Data의 `Pageable`로 한 페이지만 DB에서 꺼내요 (`LIMIT/OFFSET` + 전체 개수 `COUNT` 쿼리)
- 화면은 표 아래 `‹ 1 2 3 … ›` 버튼으로 이동. 전체글·개념글을 바꾸면 1페이지로 돌아가요

### 로그인 (JWT)
- 로그인·회원가입하면 서버가 **JWT**를 줘요 (`{ token, expiresIn: 3600, user }`). 토큰 안에 회원 번호와 만료 시간이 들어 있고 서버 비밀키로 서명돼 있어요
- 화면은 토큰을 브라우저에 저장하고 요청마다 `Authorization: Bearer {토큰}` 헤더로 보내요
- 서버는 서명과 만료 시간만 확인하면 돼서 토큰을 DB에 저장하지 않아요 (`JwtProvider`). 관리자 여부·닉네임은 매번 DB의 회원 정보로 확인해요
- 1시간이 지나면 만료 → 서버가 401 "로그인이 만료됐어요"를 주고, 화면은 토큰을 지우고 로그아웃 상태로 바뀌어요
- 로그아웃은 브라우저에서 토큰을 지우는 것으로 끝나요 (JWT는 서버에 저장하지 않으니까요)
- 요청 처리 순서: `AuthInterceptor`(`/api/**`, 토큰을 한 번 검증해 로그인 회원을 요청에 담아 둠) → `AdminInterceptor`(`/api/admin/**`, 관리자가 아니면 401/403) → `CurrentUserResolver`(담아 둔 회원을 `@CurrentUser User user` 파라미터에 넣음) → 컨트롤러
- 프론트는 Axios 인터셉터(`frontend/src/api/client.js`)가 요청마다 토큰을 붙이고, 401을 받으면 토큰을 지워요

### 추천 흐름 (AI가 추천, 기획서 3.1 캐싱 구조)
1. 전에 AI가 추천해 저장한 결과가 있으면 바로 응답 (`source: CACHE`) — GPT를 다시 안 불러서 빠르고 비용 없음
2. 없으면 GPT가 **반대쪽 목록 안에서만** 3개를 골라 저장 후 응답 (`source: AI`)
   목록에 없는 이름이 오면 서버에서 버려요 (`AiClient.parseItems`)
3. AI 키가 없거나 GPT 호출이 실패하면 기본 조합으로 대신 (`source: SEED`, 화면에 이유 안내)
   기본 조합은 AI를 쓸 수 있게 되면 다음 요청 때 AI 결과로 바뀌어요
4. AI가 답할 때마다 질문과 답변을 `ai_question` / `ai_answer`에 따로 쌓아요. `pairing`은 지금 보여 줄 추천이라 "다시 추천"하면 바뀌지만, 기록은 지우지 않아요 → 추천 카드 아래 **지난 AI 추천 기록**에서 언제든 다시 볼 수 있어요

## 관리자 (dongdong)
`dongdong`으로 로그인하면 오른쪽 위에 **관리자** 메뉴가 생겨요. 관리자 아이디는 `application.yml`의 `app.admin.login-ids`에서 바꿀 수 있어요(쉼표로 여러 명).

| 탭 | 할 수 있는 것 |
|---|---|
| AI 프롬프트 | 시스템 프롬프트(AI 역할·말투)와 질문 템플릿 수정, 저장 전 미리 테스트, 기본값 복원. 저장한 프롬프트는 H2 `ai_prompt` 테이블에 들어가요 |
| 저장된 추천 | AI가 추천해 저장한 조합 보기, 전부/종류별/항목별 비우기 (프롬프트를 바꾼 뒤 비워야 새 프롬프트로 다시 추천돼요) |
| 게시물 관리 | 모든 글 삭제. 댓글은 게시판 글 상세에서 관리자에게 보이는 삭제 버튼으로 지워요 |
| 칵테일 데이터 | 저장된 칵테일·재료 수 보기, 새로고침(TheCocktailDB에서 다시 받아 최신으로 갱신), 첫 글자를 골라 더 받아 DB에 저장 |

질문 템플릿의 자리표시자: `{question}`(술 "소주"에 어울리는 안주), `{subject}`(소주), `{candidates}`(후보 목록, 필수).
응답 형식(JSON) 안내는 서버가 항상 맨 뒤에 붙여서, 프롬프트를 바꿔도 응답을 읽을 수 있어요.

### 데이터 출처
- 술 목록: 주세법 주종 분류 + 한국농수산식품유통공사 전통주정보 (`drinks.json`, 술 종류 28개·전통주 제품 1,227개)
- 안주 목록: 식약처 「전국통합식품영양성분정보(음식) 표준데이터」 (`foods.json`, 안주 531개)
- 두 JSON은 `data-tools/build_data.py`로 공공데이터 CSV에서 만들어요
- 칵테일: TheCocktailDB API(`search.php?f=첫글자`)로 받아 DB에 저장. 서버를 켤 때마다 받아 DB를 최신으로 맞추고(새 칵테일 추가, 있던 칵테일 갱신), 관리자 화면의 새로고침으로도 다시 받아요. 화면은 항상 DB에서 읽어요. 인터넷이 안 되면 같은 형식의 `cocktails-sample.json`을 대신 저장했다가, 나중에 API로 받으면 진짜 데이터로 바꿔요

## 배포 (Docker, 화면 + 서버 한 번에)

`Dockerfile`이 React 화면을 빌드해서 Spring Boot 안(`static`)에 넣고, jar 하나로 실행해요. 주소 하나로 화면과 API가 같이 열려요.
- `/api/**` → Spring Boot API, 나머지 주소 → React 화면 (`/board`에서 새로고침해도 됨, `SpaConfig`)
- 배포 설정은 `application-prod.yml` (Dockerfile이 `SPRING_PROFILES_ACTIVE=prod`로 켬): H2 콘솔 꺼짐, 포트는 `PORT` 환경변수

### Render에 올리기
1. 이 프로젝트를 GitHub에 올려요 (`.env`는 안 올라가요)
2. Render → **New → Web Service** → 저장소 연결
   - Language(Runtime): **Docker**, Root Directory: **비워 둠**, Dockerfile Path: `./Dockerfile`
3. **Environment**에 환경변수 추가

   | 이름 | 값 | |
   |---|---|---|
   | `JWT_SECRET` | 영문·숫자 32자 이상 아무 문자열 | 필수 (없으면 서버가 안 켜짐) |
   | `ADMIN_PASSWORD` | 관리자 `dongdong` 비밀번호 | 필수 (처음 켤 때 시연용 계정을 이 비밀번호로 만듦) |
   | `ADMIN_SIGNUP_CODE` | 팀만 아는 코드 | 선택 (회원가입 때 넣으면 관리자로 가입) |
   | `OPENAI_API_KEY` | `sk-...` | 없으면 AI 대신 기본 조합만 |
   | `OPENAI_MODEL` | `gpt-6-luna` | 선택 |
4. **Create Web Service** → 빌드 로그에 `Started HanjanApplication`이 보이면 `https://서비스이름.onrender.com`으로 접속

처음 빌드는 화면·서버 라이브러리를 다 받아서 몇 분 걸려요. 이후 GitHub에 올릴 때마다 자동으로 다시 배포돼요.

### 데이터 주의
- DB는 컨테이너 안 `/app/data`의 H2 파일이라 **다시 배포하거나 서버가 재시작되면 처음 상태로 돌아가요** (회원·게시글·AI 기록)
- 남기려면: Render 유료 플랜의 **Disk**를 `/app/data`에 연결하거나, MySQL로 옮겨요 (`build.gradle`에서 `mysql-connector-j` 주석 해제 + 환경변수 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`)
- Render 무료 플랜은 한동안 접속이 없으면 서버가 잠들어서, 다음 첫 접속이 느려요

### 내 컴퓨터에서 미리 확인 (Docker Desktop 필요)
```bash
docker build -t hanjan .
docker run -p 8080:8080 -e JWT_SECRET=local-test-secret-key-0123456789abcdef -e ADMIN_PASSWORD=password1 hanjan
```
→ http://localhost:8080

## DB (H2)

따로 설치할 것 없이 **서버가 켜질 때 H2 DB도 같이 켜져요.** 파일 모드라 서버를 꺼도 데이터가 남아요.

- DB 파일: 실행한 위치 아래 `data/hanjan.mv.db` (보통 `backend/data/`)
- 처음 상태로 되돌리기: 서버를 끄고 `data` 폴더를 지운 뒤 다시 실행 → 테이블과 시연용 데이터가 새로 만들어져요
- 시연용 데이터(테스트 계정, 게시글 3개, 인기 조합 좋아요)는 **테이블이 비어 있을 때만** 들어가요 (`DataInitializer`)

### H2 콘솔로 DB 보기
1. 백엔드를 켠 상태에서 http://localhost:8080/h2-console 접속
2. 아래처럼 입력하고 **Connect**
   - JDBC URL: `jdbc:h2:file:./data/hanjan;MODE=MySQL;DATABASE_TO_LOWER=TRUE;AUTO_SERVER=TRUE`
   - User Name: `sa`, Password: 비움
3. 왼쪽 테이블 목록에서 확인하거나 SQL 실행. 예) `SELECT * FROM users;`, `SELECT * FROM post;`

콘솔에서 "Database not found"가 나오면 JDBC URL의 경로가 서버가 쓰는 파일과 다른 거예요. 서버를 실행한 폴더 기준이라서, VS Code에서 프로젝트 최상위 폴더로 실행했다면 `./backend/data/hanjan`이 아니라 `./data/hanjan`인지 확인하세요.

### 테이블 (JPA가 엔티티를 보고 자동으로 만들어요, `ddl-auto: update`)

| 테이블 | 엔티티 | 내용 |
|---|---|---|
| `users` | `User` | 회원 (아이디·닉네임 UNIQUE, 비밀번호는 BCrypt) |
| `post` | `Post` | 게시글 (작성자 → users N:1, 추천·비추천 수) |
| `post_comment` | `Comment` | 댓글 (글 → post N:1) |
| `post_vote` | `PostVote` | 추천 기록, UNIQUE(post_id, user_id)로 한 글에 한 번만 |
| `pairing` | `Pairing` | AI·기본 조합 캐시, UNIQUE(kind, subject, item) |
| `pairing_like` | `PairingLike` | 조합 좋아요, UNIQUE(pair_key, client_id). 인기 조합은 GROUP BY로 집계 |
| `ai_prompt` | `AiPrompt` | 관리자가 수정한 AI 프롬프트 (없으면 기본 프롬프트) |
| `ai_question` | `AiQuestion` | AI에게 한 질문 기록 (종류·항목·다시 추천 여부·모델·시간) |
| `ai_answer` | `AiAnswer` | AI 답변 한 줄씩 (질문 → ai_question N:1, 추천 이름·이유·순서) |
| `cocktail` | `CocktailEntity` | 칵테일 (id = TheCocktailDB idDrink, 한국어 이름, 조리법, 베이스 술, 출처 API/SAMPLE) |
| `ingredient` | `Ingredient` | 칵테일 재료 (영어 이름 UNIQUE, 한국어 이름) |
| `cocktail_ingredient` | `CocktailIngredient` | 칵테일-재료 N:M 연결 + 용량, UNIQUE(cocktail_id, ingredient_id) |

DB에 넣지 않은 것
- 술·안주 목록: JSON 기준 데이터라 서버 시작 때 메모리에 올려요 (`CatalogRepository`)
- 더치페이: 계산만 하고 저장하지 않아요. 입력값은 브라우저에 저장

### MySQL로 옮길 때
1. `build.gradle`에서 `mysql-connector-j` 주석 해제
2. `application.yml`의 `spring.datasource`를 파일 맨 아래 주석의 MySQL 설정으로 교체
3. 엔티티·리포지토리 코드는 그대로 써요

## 아직 안 한 것
- Spring Security 필터 체인 (JWT는 적용했고, 로그인 확인은 인터셉터 + `@CurrentUser` 리졸버, 관리자 API는 `AdminInterceptor`로 막아요)
- 게시판 글 수정·검색
- 술·안주 목록을 DB 테이블로 옮기기 (지금은 JSON을 메모리에 올림)
