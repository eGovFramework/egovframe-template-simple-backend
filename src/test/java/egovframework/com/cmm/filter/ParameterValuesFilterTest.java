package egovframework.com.cmm.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.EnumSet;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class ParameterValuesFilterTest {

    @Test
    void repeatedValuesRemainLiteralAndIndependentOfCallerChanges() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String[] expected = {"A&B", "A&amp;B", "<한글>\"'", "&#38;", ""};
        request.setParameter("value", expected.clone());
        ServletRequest filtered = filter(request);

        String[] values = filtered.getParameterValues("value");
        assertThat(values).containsExactly(expected);
        values[0] = "changed";
        assertThat(filtered.getParameter("value")).isEqualTo("A&B");
        assertThat(filtered.getParameterValues("value")).containsExactly(expected);
        assertThat(filtered.getParameterMap().get("value")).containsExactly(expected);
        assertThat(request.getParameterValues("value")).containsExactly(expected);
    }

    @Test
    void missingEmptyAndNullValuesRemainDistinct() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("empty", new String[0]);
        request.setParameter("nullable", new String[] {null, "", "&"});
        ServletRequest filtered = filter(request);

        assertThat(filtered.getParameter("missing")).isNull();
        assertThat(filtered.getParameterValues("missing")).isNull();
        assertThat(filtered.getParameterValues("empty")).isEmpty();
        assertThat(filtered.getParameter("nullable")).isNull();
        assertThat(filtered.getParameterValues("nullable")).containsExactly(null, "", "&");
    }

    @Test
    void repeatedFormFieldsSurviveTomcatDecoding(@TempDir Path directory) throws Exception {
        var factory = new TomcatServletWebServerFactory(0);
        var address = InetAddress.getLoopbackAddress();
        factory.setAddress(address);
        factory.setBaseDirectory(directory.toFile());
        var server = factory.getWebServer(context -> {
            context.addFilter("parameters", new ParameterValuesFilter())
                    .addMappingForUrlPatterns(EnumSet.of(DispatcherType.REQUEST), false, "/*");
            context.addServlet("form", new HttpServlet() {
                @Override
                protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
                    request.setCharacterEncoding(StandardCharsets.UTF_8.name());
                    response.setContentType("text/plain;charset=UTF-8");
                    String first = request.getParameter("value");
                    request.getParameterValues("value")[0] = "changed";
                    response.getWriter().print(first + "\n" + String.join("|", request.getParameterValues("value"))
                            + "\n" + request.getParameter("value"));
                }
            }).addMapping("/form");
        });
        try {
            server.start();
            String raw = "<>&\"' 한글 &lt;";
            String form = "value=" + URLEncoder.encode(raw, StandardCharsets.UTF_8) + "&value=A%26B&value=";
            URI url = new URI("http", null, address.getHostAddress(), server.getPort(), "/form", null, null);
            var request = HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/x-www-form-urlencoded;charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).isEqualTo(raw + "\n" + raw + "|A&B|\n" + raw);
        } finally {
            server.stop();
        }
    }

    private ServletRequest filter(MockHttpServletRequest request) throws Exception {
        MockFilterChain chain = new MockFilterChain();
        new ParameterValuesFilter().doFilter(request, new MockHttpServletResponse(), chain);
        return chain.getRequest();
    }
}
