# Swagger 사용방법 가이드

## 개요

Swagger는 REST API를 문서화하고 테스트할 수 있는 도구입니다. 이 가이드는 egovframework Simple Backend 템플릿에서 Swagger를 사용하는 방법을 설명합니다.

## 1. Swagger UI 접속

Swagger 는 **관리자(`ROLE_ADMIN`)로 로그인한 경우에만** 제공됩니다. API 목록이 외부에 노출되지 않도록 하기 위한 조치입니다.

### 기본 접속 정보
- **Swagger 3.x**: `http://localhost:8080/swagger-ui/index.html`
- **기본 포트**: 8080 (application.properties에서 변경 가능)

### 접속 절차
1. Spring Boot 애플리케이션과 React 앱(`http://localhost:3000`)을 구동
2. React 앱에서 관리자 계정(`admin` / `Admin@1234`)으로 로그인
3. **같은 브라우저**에서 Swagger UI URL로 접속
4. API 엔드포인트 목록이 표시되는지 확인

### 로그인하지 않은 경우
- 프론트엔드 로그인 화면으로 이동합니다. 이동할 주소는 `application.properties` 의 `Globals.Swagger.LoginUrl` 로 지정합니다(기본값 `http://localhost:3000/login`).
- 로그인 후 Swagger 로 자동 복귀하지 않으므로 Swagger UI URL을 다시 엽니다.
- 일반 사용자 계정으로 로그인한 상태에서는 `403 Forbidden` 이 반환됩니다.

## 2. API 인증 설정

### 인증 방식
- 로그인하면 서버가 JWT 토큰을 `ACCESS_TOKEN` 쿠키(httpOnly)로 내려줍니다.
- 같은 브라우저에서 연 Swagger UI 는 이 쿠키를 함께 전송하므로, 별도의 **[Authorize]** 절차 없이 보호된 API 를 호출할 수 있습니다.
- Swagger 는 로그인 전에는 열리지 않으므로 Swagger 에서 `/auth/login-jwt` 로 직접 로그인할 수 없습니다.
- `/auth/login-jwt` 는 토큰을 응답 본문에 싣지 않고 쿠키로만 내려줍니다. 응답에서 토큰을 복사해 **[Authorize]** 에 넣는 방식은 사용할 수 없습니다.

### Swagger 에서 로그인 API 를 실행하는 경우
관리자로 Swagger 에 들어온 뒤에는 `/auth/login-jwt` 를 **[Try it out]** 으로 실행할 수 있습니다. `password` 에는 평문이 아닌 1차 해싱된 값을 넣습니다(프론트엔드 프로젝트의 `src/utils/passwordHash.js` 참고).
- 실행하면 브라우저의 `ACCESS_TOKEN` 쿠키가 **그 계정의 것으로 교체**됩니다. 이후 Swagger 에서 호출하는 API 는 그 계정의 권한으로 나갑니다.
- 일반 사용자 계정으로 실행한 뒤 Swagger 화면을 새로고침하면 `403 Forbidden` 이 됩니다. 다시 열려면 React 앱에서 관리자로 로그인합니다.

### [Authorize] 버튼
- 서버는 쿠키의 토큰을 먼저 확인하고, 쿠키가 없을 때만 `Authorization` 헤더를 확인합니다.
- Swagger 화면이 열려 있다면 관리자 쿠키가 있는 상태이므로, **[Authorize]** 에 다른 토큰을 넣어도 쿠키가 우선합니다. 다른 사용자의 토큰으로 호출하려면 쿠키가 없는 외부 도구를 사용합니다.

### 외부 도구(Postman, curl 등)에서 호출하는 경우
1. 브라우저 개발자 도구 → Application → Cookies 에서 `ACCESS_TOKEN` 값을 복사
2. 요청의 `Authorization` 헤더에 복사한 값을 첨부

## 3. API 테스트 방법

### GET 요청 테스트
1. 원하는 GET 엔드포인트 선택
2. **[Try it out]** 버튼 클릭
3. 필요한 파라미터 입력 (있는 경우)
4. **[Execute]** 버튼 클릭
5. 응답 결과 확인

### POST/PUT/DELETE 요청 테스트
1. 관리자로 로그인한 브라우저인지 확인
2. 원하는 엔드포인트 선택
3. **[Try it out]** 버튼 클릭
4. Request body에 필요한 JSON 데이터 입력
5. **[Execute]** 버튼 클릭
6. 응답 결과 확인

## 4. 응답 코드 이해

### 성공 응답
- **200 OK**: 요청 성공
- **201 Created**: 리소스 생성 성공
- **204 No Content**: 요청 성공, 응답 본문 없음

### 오류 응답
- **401 Unauthorized**: 인증 실패 ("인가된 사용자가 아닙니다.")
- **403 Forbidden**: 접근 권한 없음
- **404 Not Found**: 리소스를 찾을 수 없음
- **500 Internal Server Error**: 서버 내부 오류

## 5. API 컨트롤러 식별

### 컨트롤러 파일 명명 규칙
- API 컨트롤러는 `~ApiController.java` 형식으로 명명
- 예시: `BoardApiController.java`, `UserApiController.java`

### Swagger UI에서 확인
- 각 컨트롤러별로 API 그룹이 구분되어 표시
- 컨트롤러 이름을 클릭하여 해당 API 목록 확인

## 6. 실제 사용 예시

### 예시 1: 게시판 목록 조회 (GET)
```
GET /api/board/list
Parameters: 
- page: 1
- size: 10
```

### 예시 2: 게시글 작성 (POST)
```
POST /api/board
Headers: Authorization: Bearer {JWT_TOKEN}
Body:
{
  "title": "게시글 제목",
  "content": "게시글 내용",
  "author": "작성자"
}
```

---

## 7. 문제 해결

### 인증 오류 시

**문제**: `401 Unauthorized` 또는 "인가된 사용자가 아닙니다."

**해결방법**:
- [ ] React 앱에서 로그인한 상태인지 확인
- [ ] 토큰이 만료되지 않았는지 확인  
- [ ] 필요시 React 앱에서 다시 로그인

### 접속 불가 시

**문제**: Swagger UI 페이지에 접속할 수 없음

**해결방법**:
- [ ] 로그인 화면으로 이동한다면 React 앱에서 관리자 계정으로 로그인했는지 확인
- [ ] `403 Forbidden` 이 나온다면 일반 사용자 계정이 아닌지 확인
- [ ] React 앱에서 로그인한 브라우저와 같은 브라우저인지 확인
- [ ] Spring Boot 애플리케이션이 정상 구동되었는지 확인
- [ ] 포트 번호가 올바른지 확인 (기본값: 8080)
- [ ] 방화벽 설정 확인
- [ ] 브라우저 캐시 삭제

### API 응답 오류 시

**문제**: API 호출 시 오류 발생

**해결방법**:
- [ ] 요청 데이터 형식이 올바른지 확인
- [ ] 필수 파라미터가 누락되지 않았는지 확인
- [ ] Content-Type 헤더 확인 (`application/json`)
- [ ] 서버 로그 확인

---

## 8. 추가 정보

### 관련 저장소

| 구분 | 저장소 | 설명 |
|------|--------|------|
| **Backend** | [egovframe-template-simple-backend](https://github.com/eGovFramework/egovframe-template-simple-backend) | 현재 프로젝트 |
| **Frontend** | [egovframe-template-simple-react](https://github.com/eGovFramework/egovframe-template-simple-react.git) | React 기반 프론트엔드 |

### 개발 환경 요구사항

| 항목 | 버전 | 비고 |
|------|------|------|
| **Java** | 1.8 이상 | JDK |
| **Maven** | 3.8.4 | 빌드 도구 |
| **Spring Boot** | - | 프레임워크 |

### 실행 명령어

```bash
# 개발 모드 실행
mvn spring-boot:run

# 특정 프로필로 실행
java -jar <jar파일명> --spring.profiles.active=<profile명>
```

---

## 요약 체크리스트

### 초기 설정
- [ ] Spring Boot 애플리케이션과 React 앱 구동
- [ ] React 앱에서 관리자 계정으로 로그인 (`admin` / `Admin@1234`)
- [ ] 같은 브라우저에서 Swagger UI 접속 확인 (`http://localhost:8080/swagger-ui/index.html`)
- [ ] API 엔드포인트 목록 확인

### API 테스트
- [ ] GET 요청 테스트 (인증 불필요)
- [ ] POST/PUT/DELETE 요청 테스트 (인증 필요)
- [ ] 응답 코드 및 결과 확인
