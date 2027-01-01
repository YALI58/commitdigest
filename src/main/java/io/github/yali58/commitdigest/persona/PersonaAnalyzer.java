package io.github.yali58.commitdigest.persona;

import io.github.yali58.commitdigest.gh.GithubClient;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 六维人格评分引擎 — 全部分数由真实 GitHub 数据确定性推导。
 * 六维：产出力 throughput / 专注深度 depth / 技术广度 breadth /
 *       社区影响力 impact / 夜行指数 nightOwl / 节奏稳定 consistency
 */
@Component
public class PersonaAnalyzer {

    private static final int WINDOW_DAYS = 90;
    private static final int MAX_REPOS_PROBED = 4;

    private final GithubClient github;
    private final Map<String, Map<String, Object>> cache = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, Object> lastReport = new java.util.concurrent.ConcurrentHashMap<>();

    /** 记住最近一次完整鉴定报告（供对话模式查询） */
    public void rememberReport(String username, Object report) {
        if (username != null && !username.isBlank()) {
            lastReport.put(username.toLowerCase(), report);
        }
    }

    public Object lastReport(String username) {
        return username == null ? null : lastReport.get(username.toLowerCase());
    }

    public Object lastReportAny() {
        return lastReport.values().stream().findFirst().orElse(null);
    }

    /** 最近一次某用户的分析结果（工具调用缓存，供 Controller 直接取证据，不经过 LLM 转写） */
    public Map<String, Object> lastAnalysis(String username) {
        return cache.getOrDefault(username == null ? "" : username.toLowerCase(), Map.of());
    }

    public PersonaAnalyzer(GithubClient github) {
        this.github = github;
    }

    public Map<String, Object> analyze(String username) {
        Map<String, Object> profile = github.userProfile(username);
        List<Map<String, Object>> repos = github.userRepos(username, 30);

        // ---- 语言广度 & 影响力原料 ----
        Set<String> languages = new HashSet<>();
        long totalStars = 0L;
        List<String> recentRepos = new ArrayList<>();
        Map<String, Integer> langRepoCount = new TreeMap<>();
        for (Map<String, Object> repo : repos) {
            String lang = (String) repo.get("language");
            if (lang != null && !lang.isBlank()) {
                languages.add(lang);
                langRepoCount.merge(lang, 1, Integer::sum);
            }
            Object stars = repo.get("stargazers_count");
            if (stars instanceof Number n) {
                totalStars += n.longValue();
            }
            String pushed = (String) repo.get("pushed_at");
            if (pushed != null && recentRepos.size() < MAX_REPOS_PROBED) {
                recentRepos.add((String) repo.get("name"));
            }
        }

        // ---- 提交统计（作息/规律/集中度）----
        int totalCommits = 0;
        Map<String, Integer> repoCommitCount = new LinkedHashMap<>();
        int[] hourHistogram = new int[24];
        Set<String> activeDays = new HashSet<>();
        int weekendCommits = 0;

        for (String repoName : recentRepos) {
            List<Map<String, Object>> commits;
            try {
                commits = github.recentCommits(username, repoName, WINDOW_DAYS);
            } catch (Exception e) {
                continue;
            }
            repoCommitCount.put(repoName, commits.size());
            totalCommits += commits.size();
            for (Map<String, Object> raw : commits) {
                String s = GithubClient.compactCommitDate(raw);
                if (s == null) continue;
                OffsetDateTime t;
                try {
                    t = OffsetDateTime.parse(s, DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                } catch (Exception e) {
                    continue;
                }
                hourHistogram[t.getHour()]++;
                activeDays.add(t.toLocalDate().toString());
                DayOfWeek dow = t.getDayOfWeek();
                if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) weekendCommits++;
            }
        }

        // ---- 六维打分（0-100，确定性公式）----
        int throughput = (int) Math.min(100, Math.log10(1 + totalCommits) / 3.0 * 100);
        double concentration = totalCommits == 0 ? 0 :
                repoCommitCount.values().stream().max(Integer::compare).orElse(0) * 1.0 / totalCommits;
        long followers = toLong(profile.get("followers"));
        int depth = (int) Math.min(100, 25 + concentration * 45
                + Math.min(30, accountAgeYears(profile) * 5));
        int breadth = (int) Math.min(100, 25 + languages.size() * 15);
        int impact = (int) Math.min(100, Math.log10(1 + followers + totalStars) / 6.0 * 100);
        int nightCommits = 0, dayCommits = 0;
        for (int h = 0; h < 24; h++) {
            if (h >= 0 && h < 6) nightCommits += hourHistogram[h];
            else dayCommits += hourHistogram[h];
        }
        int totalWithHour = nightCommits + dayCommits;
        double nightRatio = totalWithHour == 0 ? 0 : nightCommits * 1.0 / totalWithHour;
        int nightOwl = (int) Math.min(100, nightRatio * 140);
        int consistency = (int) Math.min(100, activeDays.size() * 100.0 / WINDOW_DAYS * 0.8 + (activeDays.size() > 3 ? 20 : 0));

        // ---- 结果 ----
        Map<String, Object> scores = new LinkedHashMap<>();
        scores.put("throughput", throughput);
        scores.put("depth", depth);
        scores.put("breadth", breadth);
        scores.put("impact", impact);
        scores.put("nightOwl", nightOwl);
        scores.put("consistency", consistency);

        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("recentCommits", totalCommits);
        evidence.put("windowDays", WINDOW_DAYS);
        evidence.put("languages", new ArrayList<>(languages));
        evidence.put("languageCount", languages.size());
        evidence.put("totalStars", totalStars);
        evidence.put("followers", followers);
        evidence.put("nightCommitRatio", Math.round(nightRatio * 100) + "%");
        evidence.put("activeDays", activeDays.size());
        evidence.put("weekendCommitRatio", totalCommits == 0 ? "n/a"
                : Math.round(weekendCommits * 100.0 / totalCommits) + "%");
        evidence.put("topRepoConcentration", Math.round(concentration * 100) + "%");
        evidence.put("probedRepos", repoCommitCount);
        evidence.put("accountAgeYears", Math.round(accountAgeYears(profile) * 10) / 10.0);
        evidence.put("peakHour", peakHour(hourHistogram));
        Map<String, Integer> hourMap = new LinkedHashMap<>();
        for (int h = 0; h < 24; h++) {
            hourMap.put(String.format("%02d", h), hourHistogram[h]);
        }
        evidence.put("hourHistogram", hourMap);

        Map<String, Object> out = new HashMap<>();
        out.put("scores", scores);
        out.put("evidence", evidence);
        if (cache.size() > 512) {
            cache.clear();
        }
        cache.put(username.toLowerCase(), out);
        return out;
    }

    private static double accountAgeYears(Map<String, Object> profile) {
        String created = (String) profile.get("created_at");
        if (created == null) return 1;
        try {
            OffsetDateTime t = OffsetDateTime.parse(created, DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            return Math.max(0.1, ChronoUnit.SECONDS.between(t, OffsetDateTime.now()) / 31_557_600.0);
        } catch (Exception e) {
            return 1;
        }
    }

    private static String peakHour(int[] histogram) {
        int best = 0, idx = -1;
        for (int h = 0; h < 24; h++) {
            if (histogram[h] > best) { best = histogram[h]; idx = h; }
        }
        if (idx < 0) return "n/a";
        return String.format("%02d:00", idx);
    }

    private static long toLong(Object o) {
        return o instanceof Number n ? n.longValue() : 0L;
    }
}
