package egovframework.com.jwt;

import java.io.IOException;
import java.util.Arrays;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import egovframework.com.cmm.LoginVO;
import egovframework.com.security.SwaggerAccessSupport;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * fileName       : JwtAuthenticationFilter
 * author         : crlee
 * date           : 2023/06/11
 * description    :
 * ===========================================================
 * DATE              AUTHOR             NOTE
 * -----------------------------------------------------------
 * 2023/06/11        crlee       최초 생성
 * 2026/05/13        PHJ         보안취약점 대응
 * 2026/12/15        보안권고 대응 — Swagger 경로는 만료·위조 토큰일 때 로그인 화면으로 이동
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final EgovJwtTokenUtil jwtTokenUtil;

    private final SwaggerAccessSupport swaggerAccessSupport;

    public JwtAuthenticationFilter(EgovJwtTokenUtil jwtTokenUtil, SwaggerAccessSupport swaggerAccessSupport) {
        this.jwtTokenUtil = jwtTokenUtil;
        this.swaggerAccessSupport = swaggerAccessSupport;
    }

    public static final String HEADER_STRING = "Authorization";

    private static final String ACCESS_TOKEN_COOKIE = "ACCESS_TOKEN";

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        // 1순위: httpOnly 쿠키에서 토큰 읽기
        String jwtToken = null;
        if (req.getCookies() != null) {
            for (Cookie cookie : req.getCookies()) {
                if (ACCESS_TOKEN_COOKIE.equals(cookie.getName())) {
                    jwtToken = cookie.getValue();
                    break;
                }
            }
        }
        // 2순위: Authorization 헤더 (Swagger 등 직접 호출 호환)
        if (jwtToken == null || jwtToken.trim().isEmpty()) {
            String header = req.getHeader(HEADER_STRING);
            if (header != null && !header.trim().isEmpty()) {
                jwtToken = header.startsWith("Bearer ") ? header.substring(7) : header;
            }
        }

        if (jwtToken == null || jwtToken.trim().isEmpty()) {
            chain.doFilter(req, res);
            return;
        }

        try {
            LoginVO loginVO = jwtTokenUtil.getLoginVOFromToken(jwtToken);
            String role = isAdmin(loginVO) ? "ROLE_ADMIN" : "ROLE_USER";

            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    loginVO, null, Arrays.asList(new SimpleGrantedAuthority(role))
            );
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(req));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (InvalidJwtException e) {
            // 토큰은 존재하지만 위조·만료 — 즉시 401 응답 (silent fall-through 차단)
            SecurityContextHolder.clearContext();
            // Swagger 경로는 만료된 쿠키가 남아 있어도 미로그인과 같이 로그인 화면으로 보낸다.
            if (swaggerAccessSupport.isSwaggerRequest(req)) {
                swaggerAccessSupport.redirectToLogin(res);
                return;
            }
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            res.setContentType("application/json");
            res.setCharacterEncoding("UTF-8");
            res.getWriter().write("{\"resultCode\":\"401\",\"resultMessage\":\"invalid or expired token\"}");
            return;
        }

        chain.doFilter(req, res);
    }

    private boolean isAdmin(LoginVO loginVO) {
        return "ROLE_ADMIN".equals(loginVO.getGroupNm());
    }
}
