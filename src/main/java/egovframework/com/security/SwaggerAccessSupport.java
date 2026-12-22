package egovframework.com.security;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * fileName       : SwaggerAccessSupport
 * description    : Swagger(API 문서) 경로 판별과 미로그인 시 로그인 화면 이동을 담당한다.
 *
 * Swagger 는 관리자(ROLE_ADMIN)로 로그인한 경우에만 제공한다.
 * - 접근 규칙 : SecurityConfig 가 SWAGGER_PATHS 를 hasRole("ADMIN") 으로 지정한다.
 * - 미로그인  : JwtAuthenticationEntryPoint 가 이 클래스로 프론트엔드 로그인 화면으로 보낸다.
 * - 만료·위조 토큰 : JwtAuthenticationFilter 가 같은 방식으로 로그인 화면으로 보낸다.
 * Swagger 가 아닌 API 는 기존대로 401 JSON 으로 응답한다.
 * ===========================================================
 * DATE              AUTHOR             NOTE
 * -----------------------------------------------------------
 * 2026/12/15        보안권고 대응       최초 생성
 */
@Component
public class SwaggerAccessSupport {

    /** Swagger UI 와 API 문서 경로. 접근 규칙과 경로 판별이 같은 목록을 쓴다. */
    public static final String[] SWAGGER_PATHS = {
            "/v3/api-docs/**",
            "/v3/api-docs.yaml",
            "/v3/api-docs.yaml/**",
            "/swagger-resources",
            "/swagger-resources/**",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/webjars/**", // Swagger UI 정적 리소스
    };

    private final List<RequestMatcher> matchers;

    // 로그인 화면은 프론트엔드에 있다. 요청에서 받은 값이 아니라 설정값으로만 이동한다.
    private final String loginUrl;

    public SwaggerAccessSupport(
            @Value("${Globals.Swagger.LoginUrl:http://localhost:3000/login}") String loginUrl) {
        this.loginUrl = loginUrl;
        PathPatternRequestMatcher.Builder builder = PathPatternRequestMatcher.withDefaults();
        this.matchers = Arrays.stream(SWAGGER_PATHS)
                .map(path -> (RequestMatcher) builder.matcher(path))
                .toList();
    }

    public boolean isSwaggerRequest(HttpServletRequest request) {
        for (RequestMatcher matcher : matchers) {
            if (matcher.matches(request)) {
                return true;
            }
        }
        return false;
    }

    public void redirectToLogin(HttpServletResponse response) throws IOException {
        response.sendRedirect(loginUrl);
    }
}
