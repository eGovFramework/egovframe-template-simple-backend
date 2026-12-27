package egovframework.com.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import egovframework.com.cmm.LoginVO;
import egovframework.com.jwt.EgovJwtTokenUtil;
import egovframework.com.jwt.JwtAuthenticationEntryPoint;
import jakarta.servlet.Filter;
import jakarta.servlet.ServletContext;

/**
 * 운영 SecurityConfig의 필터 체인을 검증하며 컨트롤러의 업무 인가는 검증하지 않는다.
 * 요청을 컨트롤러 대신 MockFilterChain에 전달해 허용과 차단을 구분한다.
 */
@SpringBootTest(classes = SecurityConfigAuthorizationTest.SecurityTestConfiguration.class)
class SecurityConfigAuthorizationTest {

    @Configuration(proxyBeanMethods = false)
    @TestComponent
    @EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
    @Import({SecurityConfig.class, EgovJwtTokenUtil.class, JwtAuthenticationEntryPoint.class, SwaggerAccessSupport.class})
    static class SecurityTestConfiguration {
    }

    private enum Outcome {
        UNAUTHORIZED, FORBIDDEN, PASSED
    }

    private enum Caller {
        ANONYMOUS(null), USER("ROLE_USER"), ADMIN("ROLE_ADMIN");

        private final String groupNm;

        Caller(String groupNm) {
            this.groupNm = groupNm;
        }
    }

    private record Rule(HttpMethod method, String path, Outcome anonymous, Outcome user, Outcome admin) {
        Outcome expectedFor(Caller caller) {
            return switch (caller) {
                case ANONYMOUS -> anonymous;
                case USER -> user;
                case ADMIN -> admin;
            };
        }
    }

    // 필터에서 먼저 적용되는 명시적 역할 규칙과 뒤따르는 공개 경로를 함께 검증한다.
    private static final List<Rule> RULES = List.of(
            adminOnly(HttpMethod.GET, "/admin/authorization-matrix"),
            adminOnly(HttpMethod.GET, "/members"),
            adminOnly(HttpMethod.GET, "/members/insert"),
            authenticated(HttpMethod.GET, "/mypage"),
            authenticated(HttpMethod.PUT, "/mypage/update"),
            authenticated(HttpMethod.GET, "/inform/authorization-matrix"),
            adminOnly(HttpMethod.GET, "/schedule/month"),
            adminOnly(HttpMethod.POST, "/schedule"),
            adminOnly(HttpMethod.PUT, "/schedule/SCHDUL_AUTH_TEST"),
            adminOnly(HttpMethod.DELETE, "/schedule/SCHDUL_AUTH_TEST"),
            adminOnly(HttpMethod.GET, "/bbsMaster"),
            adminOnly(HttpMethod.GET, "/bbsMaster/BBSMSTR_AUTH_TEST"),
            adminOnly(HttpMethod.GET, "/bbsUseInf"),
            adminOnly(HttpMethod.GET, "/bbsUseInf/SYSTEM_AUTH_TEST/BBSMSTR_AUTH_TEST"),
            adminOnly(HttpMethod.GET, "/notUsedBbsMaster"),

            // AUTH_WHITELIST: 메서드 제한이 없는 공개 경로.
            publicRoute(HttpMethod.GET, "/"),
            publicRoute(HttpMethod.GET, "/error"),
            publicRoute(HttpMethod.POST, "/login/authorization-matrix"),
            publicRoute(HttpMethod.POST, "/auth/login-jwt"),
            publicRoute(HttpMethod.GET, "/auth/oauth-state"),
            publicRoute(HttpMethod.GET, "/auth/logout"),
            publicRoute(HttpMethod.GET, "/auth/me"), // 익명 401 응답은 필터가 아닌 컨트롤러의 책임이다.
            publicRoute(HttpMethod.POST, "/etc/member_insert"),
            publicRoute(HttpMethod.GET, "/css/authorization-matrix.css"),
            publicRoute(HttpMethod.GET, "/js/authorization-matrix.js"),
            publicRoute(HttpMethod.GET, "/images/authorization-matrix.png"),
            publicRoute(HttpMethod.GET, "/static/authorization-matrix.txt"),
            publicRoute(HttpMethod.GET, "/favicon.ico"),
            publicRoute(HttpMethod.GET, "/index.html"),
            publicRoute(HttpMethod.GET, "/actuator/health"),
            publicRoute(HttpMethod.GET, "/actuator/health/readiness"),
            publicRoute(HttpMethod.GET, "/actuator/health/liveness"),

            // AUTH_GET_WHITELIST: /schedule/month의 ADMIN 규칙이 /schedule/{schdulId}보다 우선한다.
            publicRoute(HttpMethod.GET, "/mainPage"),
            publicRoute(HttpMethod.GET, "/board"),
            publicRoute(HttpMethod.GET, "/board/BBSMSTR_AUTH_TEST/1"),
            publicRoute(HttpMethod.GET, "/boardFileAtch/BBSMSTR_AUTH_TEST"),
            publicRoute(HttpMethod.GET, "/schedule/daily"),
            publicRoute(HttpMethod.GET, "/schedule/week"),
            publicRoute(HttpMethod.GET, "/schedule/SCHDUL_AUTH_TEST"),
            publicRoute(HttpMethod.GET, "/image"),
            publicRoute(HttpMethod.GET, "/file"),

            // anyRequest().authenticated(): 공개 GET의 POST 및 공개하지 않은 actuator 경로.
            authenticated(HttpMethod.POST, "/file"),
            authenticated(HttpMethod.POST, "/board"),
            authenticated(HttpMethod.GET, "/actuator/env"),
            authenticated(HttpMethod.GET, "/authorization-matrix/unmapped"));

    @Autowired
    private ServletContext servletContext;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private EgovJwtTokenUtil jwtTokenUtil;

    static Stream<Arguments> authorizationMatrix() {
        return RULES.stream().flatMap(rule -> Stream.of(Caller.values())
                .map(caller -> Arguments.of(rule.method(), rule.path(), caller, rule.expectedFor(caller))));
    }

    @ParameterizedTest(name = "{0} {1} / {2} -> {3}")
    @MethodSource("authorizationMatrix")
    void appliesProductionAuthorizationRules(HttpMethod method, String path, Caller caller, Outcome expected)
            throws Exception {
        assertAccess(method, path, caller, expected);
    }

    // 익명 리다이렉트와 문서·UI 본문의 접근은 SwaggerAccessSecurityTest에서 검증한다.
    @ParameterizedTest
    @ValueSource(strings = {"/swagger-ui.html", "/swagger-resources", "/swagger-resources/configuration/ui",
            "/webjars/swagger-ui/index.html"})
    void onlyAdminsCanAccessSwaggerResources(String path) throws Exception {
        assertAccess(HttpMethod.GET, path, Caller.USER, Outcome.FORBIDDEN);
        assertAccess(HttpMethod.GET, path, Caller.ADMIN, Outcome.PASSED);
    }

    private void assertAccess(HttpMethod method, String path, Caller caller, Outcome expected) throws Exception {
        MockHttpServletRequest request = request(method, path).buildRequest(servletContext);
        if (caller != Caller.ANONYMOUS) {
            LoginVO loginVO = new LoginVO();
            loginVO.setId("authorization-matrix");
            loginVO.setUniqId("AUTHORIZATION_MATRIX");
            loginVO.setGroupNm(caller.groupNm);
            request.addHeader("Authorization", "Bearer " + jwtTokenUtil.generateToken(loginVO));
        }

        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain downstream = new MockFilterChain();
        springSecurityFilterChain.doFilter(request, response, downstream);

        if (expected == Outcome.PASSED) {
            assertNotNull(downstream.getRequest(), "허용된 요청이 다음 필터에 전달되지 않았다");
        } else {
            assertNull(downstream.getRequest(), "차단된 요청이 다음 필터에 전달되었다");
            assertEquals(expected == Outcome.UNAUTHORIZED ? 401 : 403, response.getStatus());
        }
    }

    private static Rule adminOnly(HttpMethod method, String path) {
        return new Rule(method, path, Outcome.UNAUTHORIZED, Outcome.FORBIDDEN, Outcome.PASSED);
    }

    private static Rule authenticated(HttpMethod method, String path) {
        return new Rule(method, path, Outcome.UNAUTHORIZED, Outcome.PASSED, Outcome.PASSED);
    }

    private static Rule publicRoute(HttpMethod method, String path) {
        return new Rule(method, path, Outcome.PASSED, Outcome.PASSED, Outcome.PASSED);
    }
}
