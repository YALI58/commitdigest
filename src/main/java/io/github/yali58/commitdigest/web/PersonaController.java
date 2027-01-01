package io.github.yali58.commitdigest.web;

import io.github.yali58.commitdigest.chat.ChatService;
import io.github.yali58.commitdigest.gh.GithubClient;
import io.github.yali58.commitdigest.persona.PersonaAnalyzer;
import io.github.yali58.commitdigest.persona.PersonaReport;
import io.github.yali58.commitdigest.persona.RankEngine;
import io.github.yali58.commitdigest.persona.Title;
import io.github.yali58.commitdigest.persona.TitleRegistry;
import io.github.yali58.commitdigest.tools.PersonaTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class PersonaController {

    private static final Map<String, Integer> RARITY_RANK = Map.of(
            "legend", 4, "epic", 3, "rare", 2, "common", 1);

    private final ChatClient chatClient;
    private final PersonaTools tools;
    private final PersonaAnalyzer analyzer;
    private final TitleRegistry titles;
    private final ChatService chatService;

    public PersonaController(ChatClient chatClient, GithubClient github,
                            PersonaAnalyzer analyzer, TitleRegistry titles, ChatService chatService) {
        this.chatClient = chatClient;
        this.tools = new PersonaTools(github, analyzer);
        this.analyzer = analyzer;
        this.titles = titles;
        this.chatService = chatService;
    }

    public record PersonaRequest(String username) {}

    public record TitleView(String id, String name, String rarity, String flavor) {}

    public record StatView(int value, String rankLetter, String rankCn, String rankColor, int level) {}

    public record OverallView(int power, int level, String rankLetter, String rankCn, String rankColor,
                               Map<String, StatView> stats) {}

    public record GameReport(TitleView mainTitle, List<TitleView> badges, String aiTitle,
                             String tagline, Map<String, Integer> scores,
                             OverallView overall,
                             Map<String, String> dimensionComments, String verdict, String shareText,
                             Map<String, Object> evidence) {}

    @PostMapping("/api/persona")
    public GameReport persona(@RequestBody PersonaRequest req) {
        String username = req.username() == null ? "" : req.username().trim();
        if (username.isEmpty() || !username.matches("[A-Za-z0-9-]{1,39}")) {
            throw new IllegalArgumentException("invalid github username");
        }
        PersonaReport report = chatClient.prompt()
                .tools(tools)
                .user("鉴定 GitHub 用户 @" + username + " 的开发者人格，输出六维人格报告。")
                .call()
                .entity(PersonaReport.class);
        Map<String, Object> cached = analyzer.lastAnalysis(username);
        @SuppressWarnings("unchecked")
        Map<String, Integer> engineScores = (Map<String, Integer>) cached.get("scores");
        if (engineScores == null || engineScores.size() != 6) {
            throw new IllegalStateException("GitHub data source unreachable — agent could not compute real scores, try again later");
        }
        if (report == null) {
            throw new IllegalStateException("agent failed to produce a valid persona report");
        }
        Map<String, Integer> scores = engineScores;
        List<Title> matched = titles.match(scores);
        Title main = matched.stream()
                .max((a, b) -> Integer.compare(
                        RARITY_RANK.getOrDefault(a.rarity(), 1),
                        RARITY_RANK.getOrDefault(b.rarity(), 1)))
                .orElse(matched.get(0));
        List<TitleView> badges = matched.stream()
                .sorted((a, b) -> Integer.compare(
                        RARITY_RANK.getOrDefault(b.rarity(), 1),
                        RARITY_RANK.getOrDefault(a.rarity(), 1)))
                .map(t -> new TitleView(t.id(), t.name(), t.rarity(), t.flavor()))
                .toList();
        Map<String, StatView> stats = new java.util.LinkedHashMap<>();
        for (var e : scores.entrySet()) {
            RankEngine.Rank r = RankEngine.rankOf(e.getValue());
            stats.put(e.getKey(), new StatView(e.getValue(), r.letter(), r.cn(), r.color(),
                    RankEngine.levelOf(e.getValue())));
        }
        int power = RankEngine.powerOf(scores);
        RankEngine.Rank oRank = RankEngine.rankOf(power);
        OverallView overall = new OverallView(power, RankEngine.levelOf(power),
                oRank.letter(), oRank.cn(), oRank.color(), stats);
        return buildGameReport(username, report, engineScores, matched, main, badges, overall);
    }

    private GameReport buildGameReport(String username, PersonaReport report, Map<String, Integer> scores,
                                       List<Title> matched, Title main, List<TitleView> badges,
                                       OverallView overall) {
        GameReport out = new GameReport(new TitleView(main.id(), main.name(), main.rarity(), main.flavor()),
                badges, report.aiTitle(), report.tagline(), scores, overall,
                report.dimensionComments(), report.verdict(), report.shareText(),
                analyzer.lastAnalysis(username).get("evidence") instanceof Map<?, ?> ev
                        ? castEvidence(ev) : Map.of());
        analyzer.rememberReport(username, out);
        return out;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castEvidence(Map<?, ?> ev) {
        return (Map<String, Object>) ev;
    }

    public record ChatRequest(String sessionId, String message) {}

    public record ChatResponse(String answer, String rewritten) {}

    @PostMapping("/api/chat")
    public ChatResponse chat(@RequestBody ChatRequest req) {
        String sid = req.sessionId() == null ? "" : req.sessionId().trim();
        String msg = req.message() == null ? "" : req.message().trim();
        if (sid.isEmpty() || sid.length() > 64 || msg.isEmpty() || msg.length() > 2000) {
            throw new IllegalArgumentException("invalid sessionId or message");
        }
        ChatService.ChatResult r = chatService.chat(sid, msg);
        return new ChatResponse(r.answer(), r.rewritten());
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of("status", "ok");
    }

    /** 对账端点：返回评分引擎实际拉到的原始统计（供 verify.sh 交叉验证，不经过 LLM） */
    @GetMapping("/api/debug/raw-stats")
    public Map<String, Object> rawStats(@org.springframework.web.bind.annotation.RequestParam String username,
                                        @org.springframework.web.bind.annotation.RequestParam(required = false) Integer days) {
        String u = username == null ? "" : username.trim();
        if (!u.matches("[A-Za-z0-9-]{1,39}")) {
            throw new IllegalArgumentException("invalid github username");
        }
        Map<String, Object> cached = analyzer.lastAnalysis(u);
        if (cached.isEmpty()) {
            analyzer.analyze(u);
            cached = analyzer.lastAnalysis(u);
        }
        return cached.get("evidence") instanceof Map<?, ?> ev ? castEvidence(ev) : Map.of();
    }

    @GetMapping("/api/examples")
    public List<String> examples() {
        return List.of("torvalds", "yyx990803", "krahets", "antfu");
    }
}
