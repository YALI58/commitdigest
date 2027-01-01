package io.github.yali58.commitdigest.gh;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class GithubClient {

    private final RestClient restClient;
    private final String token;
    private final String apiBase;

    public GithubClient(@Value("${github.api-base}") String apiBase,
                        @Value("${github.token:}") String token,
                        @Value("${github.trust-all-certs:false}") boolean trustAllCerts) {
        this.token = token;
        this.apiBase = apiBase.endsWith("/") ? apiBase.substring(0, apiBase.length() - 1) : apiBase;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(30_000);
        if (trustAllCerts) {
            trustAll();
        }
        this.restClient = RestClient.builder()
                .baseUrl(apiBase)
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }

    private void trustAll() {
        try {
            TrustManager[] trustAll = new TrustManager[]{new X509TrustManager() {
                public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                public void checkClientTrusted(X509Certificate[] certs, String authType) { }
                public void checkServerTrusted(X509Certificate[] certs, String authType) { }
            }};
            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, trustAll, new java.security.SecureRandom());
            HttpsURLConnection.setDefaultSSLSocketFactory(ctx.getSocketFactory());
            HttpsURLConnection.setDefaultHostnameVerifier((HostnameVerifier) (host, session) -> true);
        } catch (Exception e) {
            throw new IllegalStateException("failed to init trust-all SSL context", e);
        }
    }

    private RestClient.RequestHeadersSpec<?> auth(RestClient.RequestHeadersSpec<?> spec) {
        if (token != null && !token.isBlank()) {
            return spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        return spec;
    }

    private Map<String, Object> get(String path) {
        return auth(restClient.get().uri(java.net.URI.create(apiBase + path))).retrieve().body(Map.class);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> getList(String path) {
        return auth(restClient.get().uri(java.net.URI.create(apiBase + path))).retrieve().body(List.class);
    }

    public Map<String, Object> userProfile(String username) {
        return get("/users/" + username);
    }

    public List<Map<String, Object>> userRepos(String username, int limit) {
        return getList("/users/" + username + "/repos?sort=pushed&per_page=" + limit);
    }

    public List<Map<String, Object>> recentCommits(String owner, String repo, int days) {
        String since = Instant.now().minus(days, ChronoUnit.DAYS)
                .truncatedTo(ChronoUnit.DAYS).toString();
        return getList("/repos/" + owner + "/" + repo
                + "/commits?since=" + since + "&per_page=100");
    }

    public Map<String, Object> repoDetail(String owner, String repo) {
        return get("/repos/" + owner + "/" + repo);
    }

    @SuppressWarnings("unchecked")
    public static String compactCommitDate(Map<String, Object> raw) {
        Map<String, Object> commit = (Map<String, Object>) raw.get("commit");
        if (commit == null) return null;
        Map<String, Object> author = (Map<String, Object>) commit.get("author");
        if (author == null) return null;
        Object date = author.get("date");
        return date instanceof String s ? s : null;
    }

    public static Map<String, Object> compactCommit(Map<String, Object> raw) {
        Map<String, Object> out = new HashMap<>();
        out.put("sha", String.valueOf(raw.get("sha")).substring(0, 7));
        Map<String, Object> commit = (Map<String, Object>) raw.get("commit");
        if (commit != null) {
            Map<String, Object> author = (Map<String, Object>) commit.get("author");
            if (author != null) {
                out.put("author", author.get("name"));
                out.put("date", author.get("date"));
            }
            String msg = String.valueOf(commit.get("message"));
            int nl = msg.indexOf('\n');
            out.put("message", nl > 0 ? msg.substring(0, nl) : msg);
        }
        return out;
    }
}
