package dev.vaibhavjain.salondesk.platform.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;

import dev.vaibhavjain.salondesk.platform.testsupport.PostgresIT;

/**
 * The login exactly as the web app will do it, over real HTTP: fetch the CSRF token, then log in with the token in
 * the X-XSRF-TOKEN header and the XSRF-TOKEN cookie. MockMvc's csrf() helper skips this path, and MockMvc does not
 * apply the session cookie settings, so both are tested here.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class LoginFlowIT extends PostgresIT {

    private static final Pattern TOKEN_IN_BODY = Pattern.compile("\"token\":\"([^\"]+)\"");
    private static final Pattern CSRF_COOKIE = Pattern.compile("XSRF-TOKEN=([^;]+)");
    private static final String LOGIN_BODY =
            "{\"email\":\"admin@salondesk.test\",\"password\":\"test-admin-password\"}";

    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private AdminBootstrap adminBootstrap;

    @BeforeEach
    void setUp() {
        truncateAll();
        adminBootstrap.createAdminIfMissing();
    }

    @Test
    void webAppCanLogInWithTokenFromCsrfEndpoint() throws Exception {
        HttpResponse<String> csrf = http.send(
                HttpRequest.newBuilder(url("/api/auth/csrf")).GET().build(), HttpResponse.BodyHandlers.ofString());
        String token = find(TOKEN_IN_BODY, csrf.body());
        String cookie = find(CSRF_COOKIE, csrf.headers().firstValue("Set-Cookie").orElseThrow());

        HttpResponse<String> login = http.send(loginRequest()
                .header("Cookie", "XSRF-TOKEN=" + cookie)
                .header("X-XSRF-TOKEN", token)
                .build(), HttpResponse.BodyHandlers.ofString());

        assertThat(csrf.body()).contains("\"headerName\":\"X-XSRF-TOKEN\"");
        assertThat(login.statusCode()).isEqualTo(200);
        assertThat(login.headers().allValues("Set-Cookie")).anySatisfy(sessionCookie -> assertThat(sessionCookie)
                .startsWith("SESSION=").contains("HttpOnly", "Secure", "SameSite=Lax"));
    }

    @Test
    void loginWithoutCsrfHeaderIsRefused() throws Exception {
        HttpResponse<String> login = http.send(loginRequest().build(), HttpResponse.BodyHandlers.ofString());

        assertThat(login.statusCode()).isEqualTo(403);
        assertThat(login.body()).contains("CSRF_TOKEN_INVALID");
    }

    private HttpRequest.Builder loginRequest() {
        return HttpRequest.newBuilder(url("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(LOGIN_BODY));
    }

    private URI url(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private static String find(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        assertThat(matcher.find()).as("pattern %s in %s", pattern, text).isTrue();
        return matcher.group(1);
    }
}
