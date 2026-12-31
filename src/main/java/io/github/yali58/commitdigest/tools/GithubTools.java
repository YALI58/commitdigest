package io.github.yali58.commitdigest.tools;

import io.github.yali58.commitdigest.gh.GithubClient;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class GithubTools {

    private final GithubClient github;

    public GithubTools(GithubClient github) {
        this.github = github;
    }

    @Tool(description = "获取 GitHub 用户的公开资料：昵称、简介、所在地、粉丝数、公开仓库数、最近更新时间")
    public Map<String, Object> fetchUserProfile(
            @ToolParam(description = "GitHub 用户名，例如 torvalds") String username) {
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

    @Tool(description = "列出用户最近有推送的公开仓库，返回仓库名、简介、语言、星数、最后推送时间。用于判断哪些仓库最近活跃")
    public List<Map<String, Object>> listUserRepos(
            @ToolParam(description = "GitHub 用户名") String username,
            @ToolParam(description = "返回仓库数量上限，建议 10") Integer limit) {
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

    @Tool(description = "拉取某个仓库最近 N 天的提交列表，每条含短 sha、作者、日期、提交信息首行。用于撰写周报的核心数据")
    public List<Map<String, Object>> fetchRecentCommits(
            @ToolParam(description = "仓库所有者用户名") String owner,
            @ToolParam(description = "仓库名，不含所有者前缀") String repo,
            @ToolParam(description = "往前追溯的天数，周报通常为 7") Integer days) {
        int d = days == null ? 7 : Math.min(Math.max(days, 1), 90);
        return github.recentCommits(owner, repo, d).stream()
                .map(GithubClient::compactCommit)
                .toList();
    }

    @Tool(description = "获取单个仓库的详细信息：语言、星数、fork 数、简介、默认分支、创建时间")
    public Map<String, Object> getRepoDetail(
            @ToolParam(description = "仓库所有者用户名") String owner,
            @ToolParam(description = "仓库名") String repo) {
        Map<String, Object> raw = github.repoDetail(owner, repo);
        Map<String, Object> out = new HashMap<>();
        out.put("full_name", raw.get("full_name"));
        out.put("description", raw.get("description"));
        out.put("language", raw.get("language"));
        out.put("stars", raw.get("stargazers_count"));
        out.put("forks", raw.get("forks_count"));
        out.put("default_branch", raw.get("default_branch"));
        out.put("created_at", raw.get("created_at"));
        return out;
    }
}
