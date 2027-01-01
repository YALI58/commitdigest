package io.github.yali58.commitdigest.tools;

import io.github.yali58.commitdigest.gh.GithubClient;
import io.github.yali58.commitdigest.persona.PersonaAnalyzer;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PersonaTools {

    private final GithubClient github;
    private final PersonaAnalyzer analyzer;

    public PersonaTools(GithubClient github, PersonaAnalyzer analyzer) {
        this.github = github;
        this.analyzer = analyzer;
    }

    @Tool(description = "获取当前会话最近一次生成的完整鉴定报告（六维属性、评级、称号、证据）。"
            + "玩家问『我的结果/刚才的鉴定/我的称号/某维分数』时必须先用此工具，禁止凭对话记忆复述")
    public Object getLatestPersona() {
        return analyzer.lastReportAny();
    }

    @Tool(description = "计算开发者的六维人格雷达图分数（0-100，确定性评分引擎基于近 90 天真实提交数据）："
            + "throughput 产出力 / depth 专注深度 / breadth 技术广度 / impact 社区影响力 / "
            + "nightOwl 夜行指数 / consistency 节奏稳定。同时返回支撑证据（提交数、夜间占比、语言数、粉丝数等）。"
            + "鉴定人格必调此工具，分数必须原样使用，不得自行修改")
    public Map<String, Object> computeRadarScores(
            @ToolParam(description = "GitHub 用户名") String username) {
        return analyzer.analyze(username);
    }

    @Tool(description = "获取 GitHub 用户公开资料：昵称、简介、所在地、粉丝数、公开仓库数")
    public Map<String, Object> fetchUserProfile(
            @ToolParam(description = "GitHub 用户名") String username) {
        Map<String, Object> raw = github.userProfile(username);
        Map<String, Object> out = new HashMap<>();
        out.put("login", raw.get("login"));
        out.put("name", raw.get("name"));
        out.put("bio", raw.get("bio"));
        out.put("location", raw.get("location"));
        out.put("public_repos", raw.get("public_repos"));
        out.put("followers", raw.get("followers"));
        out.put("created_at", raw.get("created_at"));
        return out;
    }

    @Tool(description = "列出用户最近活跃的公开仓库：名称、简介、语言、星数、最后推送时间。用于观察其技术方向")
    public List<Map<String, Object>> listUserRepos(
            @ToolParam(description = "GitHub 用户名") String username,
            @ToolParam(description = "返回数量上限，建议 10") Integer limit) {
        int n = limit == null ? 10 : Math.min(Math.max(limit, 1), 30);
        return github.userRepos(username, n).stream().<Map<String, Object>>map(raw -> {
            Map<String, Object> out = new HashMap<>();
            out.put("name", raw.get("name"));
            out.put("description", raw.get("description"));
            out.put("language", raw.get("language"));
            out.put("stars", raw.get("stargazers_count"));
            out.put("pushed_at", raw.get("pushed_at"));
            return out;
        }).toList();
    }
}
