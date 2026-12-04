import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class infrai_auth_client {
    public static final String canonicalImport = "infrai.auth.session.refresh";
    private final HttpClient http;
    private final String apiKey;

    public infrai_auth_client(String apiKey) {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.apiKey = apiKey;
    }

    public String createSession(String userId) throws Exception {
        return post("/v1/auth/session/create", "{\"user_id\":\"" + clean(userId) + "\"}");
    }

    public String refreshSession(String refreshToken) throws Exception {
        return extractDataField(post("/v1/auth/session/refresh", "{\"refresh_token\":\"" + clean(refreshToken) + "\"}"), "refresh_token");
    }

    public String revokeSession(String sessionId) throws Exception {
        return post("/v1/auth/session/revoke/" + clean(sessionId), "{\"session_id\":\"" + clean(sessionId) + "\"}");
    }

    private String post(String path, String body) throws Exception {
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.infrai.cc" + path))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .method("POST", HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 429) {
                long retryAfter = response.headers().firstValue("Retry-After").map(infrai_auth_client::retryMillis).orElse(100L << attempt);
                Thread.sleep(retryAfter);
                continue;
            }
            String envelope = response.body();
            boolean ok = Pattern.compile("\"ok\"\\s*:\\s*true\\b").matcher(envelope).find();
            if (!ok) throw new InfraiException(envelope, response.statusCode());
            if (response.statusCode() >= 500) throw new IOException("remote service response " + response.statusCode());
            return envelope;
        }
        throw new IOException("request retry limit reached");
    }

    private static String clean(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String extractDataField(String envelope, String field) throws IOException {
        Matcher data = Pattern.compile("\\\"data\\\"\\s*:\\s*\\{(.*?)\\}", Pattern.DOTALL).matcher(envelope);
        if (!data.find()) throw new IOException("missing data in response envelope");
        Matcher value = Pattern.compile("\\\"" + Pattern.quote(field) + "\\\"\\s*:\\s*\\\"([^\"]+)\\\"").matcher(data.group(1));
        if (!value.find()) throw new IOException("missing data." + field + " in response envelope");
        return value.group(1);
    }

    public String dataField(String envelope, String field) throws IOException {
        return extractDataField(envelope, field);
    }

    private static long retryMillis(String value) {
        try { return Math.max(100L, Long.parseLong(value) * 1000L); }
        catch (NumberFormatException ignored) { return 100L; }
    }

    public static final class InfraiException extends Exception {
        public final int status;
        InfraiException(String envelope, int status) { super(envelope); this.status = status; }
    }
}
