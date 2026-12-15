package egovframework.com.jwt;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.databind.ObjectMapper;

import egovframework.com.cmm.ResponseCode;
import egovframework.com.cmm.service.ResultVO;
import egovframework.com.security.SwaggerAccessSupport;

/**
 * fileName       : JwtAuthenticationEntryPoint
 * author         : crlee
 * date           : 2023/06/11
 * description    :
 * ===========================================================
 * DATE              AUTHOR             NOTE
 * -----------------------------------------------------------
 * 2023/06/11        crlee       최초 생성
 * 2026/12/15        보안권고 대응 — Swagger 경로는 401 대신 프론트엔드 로그인 화면으로 이동
 */

@Component
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final SwaggerAccessSupport swaggerAccessSupport;

    public JwtAuthenticationEntryPoint(SwaggerAccessSupport swaggerAccessSupport) {
        this.swaggerAccessSupport = swaggerAccessSupport;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) throws IOException {

        // Swagger 는 브라우저로 여는 화면이므로 미로그인 시 로그인 화면으로 보낸다. 그 외 API 는 401 JSON.
        if (swaggerAccessSupport.isSwaggerRequest(request)) {
            swaggerAccessSupport.redirectToLogin(response);
            return;
        }

        ResultVO resultVO = new ResultVO();
        resultVO.setResultCode(ResponseCode.AUTH_ERROR.getCode());
        resultVO.setResultMessage(ResponseCode.AUTH_ERROR.getMessage());
        ObjectMapper mapper = new ObjectMapper();

        //Convert object to JSON string
        String jsonInString = mapper.writeValueAsString(resultVO);



        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON.toString());
        response.setCharacterEncoding("UTF-8");
        response.getWriter().println(jsonInString);

    }
}