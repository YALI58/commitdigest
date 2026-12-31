package io.github.yali58.commitdigest.web;

import io.github.yali58.commitdigest.gh.GithubClient;
import io.github.yali58.commitdigest.tools.GithubTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class DigestController {

    private final ChatClient chatClient;
    private final GithubTools tools;

    public DigestController(ChatClient chatClient, GithubClient githubClient) {
        this.chatClient = chatClient;
        this.tools = new GithubTools(githubClient);
    }

    public record DigestRequest(String username, Integer days) {}

    public record DigestResponse(String report) {}

    @PostMapping("/api/digest")
    public DigestResponse digest(@RequestBody DigestRequest req) {
        String username = req.username() == null ? "" : req.username().trim();
        if (username.isEmpty() || !username.matches("[A-Za-z0-9-]{1,39}")) {
            throw new IllegalArgumentException("invalid github username");
        }
        int days = req.days() == null ? 7 : Math.min(Math.max(req.days(), 1), 90);
        String answer = chatClient.prompt()
                .tools(tools)
                .user("请为 GitHub 用户 @" + username + " 生成最近 " + days + " 天的活动周报。")
                .call()
                .content();
        return new DigestResponse(answer == null ? "" : answer.trim());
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
