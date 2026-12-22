package egovframework.com.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import egovframework.com.cmm.LoginVO;
import egovframework.com.jwt.EgovJwtTokenUtil;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;

/**
 * Swagger 접근 규칙 검증 (보안권고 대응).
 * - 미로그인        : 프론트엔드 로그인 화면으로 이동(302)
 * - 일반 사용자     : 403
 * - 관리자          : 제공
 * - 만료·위조 토큰  : 프론트엔드 로그인 화면으로 이동(302)
 * - Swagger 가 아닌 API 는 기존대로 401 JSON
 */
@SpringBootTest
@TestPropertySource(properties = "Globals.Swagger.LoginUrl=http://front.test/login")
class SwaggerAccessSecurityTest {

    private static final String LOGIN_URL = "http://front.test/login";
    private static final String ACCESS_TOKEN_COOKIE = "ACCESS_TOKEN";

    @Autowired
    private WebApplicationContext context;

    @Autowired
    @Qualifier("springSecurityFilterChain")
    private Filter springSecurityFilterChain;

    @Autowired
    private EgovJwtTokenUtil jwtTokenUtil;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(springSecurityFilterChain)
                .build();
    }

    private Cookie tokenCookie(String id, String groupNm) {
        LoginVO loginVO = new LoginVO();
        loginVO.setId(id);
        loginVO.setName(id);
        loginVO.setUserSe("USR");
        loginVO.setUniqId("TEST_" + id);
        loginVO.setGroupNm(groupNm);
        return new Cookie(ACCESS_TOKEN_COOKIE, jwtTokenUtil.generateToken(loginVO));
    }

    @DisplayName("미로그인으로 Swagger 경로에 접근하면 로그인 화면으로 이동한다")
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "/swagger-ui.html",
            "/swagger-ui/index.html",
            "/v3/api-docs",
            "/v3/api-docs.yaml",
            "/v3/api-docs/swagger-config",
            "/swagger-resources",
            "/webjars/swagger-ui/index.html",
    })
    void anonymousIsRedirectedToLogin(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(LOGIN_URL));
    }

    @DisplayName("일반 사용자는 Swagger 경로에 접근할 수 없다(403)")
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"/swagger-ui/index.html", "/v3/api-docs", "/v3/api-docs.yaml"})
    void userIsForbidden(String path) throws Exception {
        mockMvc.perform(get(path).cookie(tokenCookie("user", "ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    @DisplayName("관리자는 API 문서를 받을 수 있다")
    @Test
    void adminCanReadApiDocs() throws Exception {
        mockMvc.perform(get("/v3/api-docs").cookie(tokenCookie("admin", "ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @DisplayName("관리자는 Swagger UI 화면을 열 수 있다")
    @Test
    void adminCanOpenSwaggerUi() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html").cookie(tokenCookie("admin", "ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @DisplayName("만료·위조 토큰으로 Swagger 경로에 접근하면 로그인 화면으로 이동한다")
    @Test
    void invalidTokenOnSwaggerIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html").cookie(new Cookie(ACCESS_TOKEN_COOKIE, "forged.token.value")))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(LOGIN_URL));
    }

    @DisplayName("Swagger 가 아닌 보호 API 는 미로그인 시 기존대로 401 JSON 을 응답한다")
    @Test
    void anonymousOnProtectedApiStillGets401Json() throws Exception {
        mockMvc.perform(get("/mypage"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @DisplayName("Swagger 가 아닌 API 는 만료·위조 토큰일 때 기존대로 401 JSON 을 응답한다")
    @Test
    void invalidTokenOnApiStillGets401Json() throws Exception {
        mockMvc.perform(get("/mypage").cookie(new Cookie(ACCESS_TOKEN_COOKIE, "forged.token.value")))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
    }

    @DisplayName("헬스체크는 인증 없이 접근할 수 있다")
    @Test
    void healthIsStillPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
