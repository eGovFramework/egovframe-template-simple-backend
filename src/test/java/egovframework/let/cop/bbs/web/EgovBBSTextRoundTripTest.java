package egovframework.let.cop.bbs.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import egovframework.com.cmm.LoginVO;
import egovframework.com.jwt.EgovJwtTokenUtil;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class EgovBBSTextRoundTripTest {
    private static final String BBS_ID = "BBSMSTR_AAAAAAAAAAAA";
    private static final String AUTHOR = "TEXT_ROUND_TRIP";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper mapper;
    @Autowired private EgovJwtTokenUtil jwt;

    @ParameterizedTest
    @ValueSource(strings = {"A&B", "A&amp;B", "일반 공지 233"})
    void savingUnchangedDetailTwicePreservesStoredText(String title) throws Exception {
        String body = "R&D 한글 <표기> \"' &lt;표기&gt; &#38;";
        LoginVO admin = new LoginVO();
        admin.setId(AUTHOR);
        admin.setUniqId(AUTHOR);
        admin.setName("게시글 테스트");
        admin.setGroupNm("ROLE_ADMIN");
        String auth = "Bearer " + jwt.generateToken(admin);

        mvc.perform(multipart("/board").header("Authorization", auth)
                        .param("bbsId", BBS_ID).param("nttSj", title).param("nttCn", body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultCode").value(200));
        long id = jdbc.queryForObject("SELECT NTT_ID FROM LETTNBBS WHERE BBS_ID = ? AND FRST_REGISTER_ID = ?",
                Long.class, BBS_ID, AUTHOR);

        JsonNode detail = checkDetail(id, title, body);
        for (int i = 0; i < 2; i++) {
            // 수정 화면처럼 직전 상세 응답을 그대로 폼으로 보낸다.
            mvc.perform(multipart(HttpMethod.PUT, "/board/{id}", id).header("Authorization", auth)
                            .param("bbsId", BBS_ID).param("nttSj", detail.get("nttSj").asText())
                            .param("nttCn", detail.get("nttCn").asText()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.resultCode").value(200));
            detail = checkDetail(id, title, body);
        }
    }

    private JsonNode checkDetail(long id, String title, String body) throws Exception {
        assertThat(jdbc.queryForMap("SELECT NTT_SJ, NTT_CN FROM LETTNBBS WHERE BBS_ID = ? AND NTT_ID = ?", BBS_ID, id))
                .containsEntry("NTT_SJ", title).containsEntry("NTT_CN", body);
        String json = mvc.perform(get("/board/{bbsId}/{id}", BBS_ID, id))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resultCode").value(200))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(json).doesNotContain("<", ">", "&", "'");
        JsonNode detail = mapper.readTree(json).at("/result/boardVO");
        assertThat(detail.path("nttSj").asText()).isEqualTo(title);
        assertThat(detail.path("nttCn").asText()).isEqualTo(body);
        return detail;
    }
}
