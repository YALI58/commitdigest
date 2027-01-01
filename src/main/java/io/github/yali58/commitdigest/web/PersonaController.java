package io.github.yali58.commitdigest.web;

import io.github.yali58.commitdigest.gh.GithubClient;
import io.github.yali58.commitdigest.persona.PersonaAnalyzer;
import io.github.yali58.commitdigest.persona.PersonaReport;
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

    public PersonaController(ChatClient chatClient, GithubClient github,
                            PersonaAnalyzer analyzer, TitleRegistry titles) {
        this.chatClient = chatClient;
        this.tools = new PersonaTools(github, analyzer);
        this.analyzer = analyzer;
        this.titles = titles;
    }

    public record PersonaRequest(String username) {}

    public record TitleView(String name, String rarity, String flavor) {}

    public record GameReport(TitleView mainTitle, List<TitleView> badges, String aiTitle,
                             String tagline, Map<String, Integer> scores,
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
                .map(t -> new TitleView(t.name(), t.rarity(), t.flavor()))
                .toList();
        return new GameReport(new TitleView(main.name(), main.rarity(), main.flavor()),
                badges, report.aiTitle(), report.tagline(), scores,
                report.dimensionComments(), report.verdict(), report.shareText(),
                analyzer.lastAnalysis(username).get("evidence") instanceof Map<?, ?> ev
                        ? castEvidence(ev) : Map.of());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castEvidence(Map<?, ?> ev) {
        return (Map<String, Object>) ev;
    }

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of("status", "ok");
    }

    @GetMapping("/api/examples")
    public List<String> examples() {
        return List.of("torvalds", "yyx990803", "krahets", "antfu");
    }
}
