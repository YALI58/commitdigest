package io.github.yali58.commitdigest.web;

import io.github.yali58.commitdigest.gh.GithubClient;
import io.github.yali58.commitdigest.persona.PersonaAnalyzer;
import io.github.yali58.commitdigest.persona.PersonaReport;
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

    private final ChatClient chatClient;
    private final PersonaTools tools;

    public PersonaController(ChatClient chatClient, GithubClient github, PersonaAnalyzer analyzer) {
        this.chatClient = chatClient;
        this.tools = new PersonaTools(github, analyzer);
    }

    public record PersonaRequest(String username) {}

    @PostMapping("/api/persona")
    public PersonaReport persona(@RequestBody PersonaRequest req) {
        String username = req.username() == null ? "" : req.username().trim();
        if (username.isEmpty() || !username.matches("[A-Za-z0-9-]{1,39}")) {
            throw new IllegalArgumentException("invalid github username");
        }
        PersonaReport report = chatClient.prompt()
                .tools(tools)
                .user("鉴定 GitHub 用户 @" + username + " 的开发者人格，输出六维人格报告。")
                .call()
                .entity(PersonaReport.class);
        if (report == null || report.scores() == null || report.scores().size() != 6) {
            throw new IllegalStateException("agent failed to produce a valid persona report");
        }
        return report;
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
