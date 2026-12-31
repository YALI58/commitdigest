# CommitDigest

GitHub 活动周报 Agent —— 输入一个 GitHub 用户名，Agent 自主调用工具（查资料 → 拉仓库 → 取提交），生成一份中文 Markdown 周报。

Spring Boot + Spring AI 的极简 tool-calling agent 示例：**1 个 Controller、4 个工具、1 个单文件 WebUI**。

## 快速开始

```bash
# 1. 配置（任意 OpenAI 兼容网关均可）
export LLM_BASE_URL=http://127.0.0.1:3425   # 或 https://api.openai.com 等兼容网关
export LLM_API_KEY=sk-xxx
export LLM_MODEL=auto/qwen4-35b-a3b          # 网关里任意支持 function calling 的模型
export GITHUB_TOKEN=ghp_xxx                  # 可选，不配走匿名限流（60 次/小时）

# 2. 启动（二选一）
mvn spring-boot:run
mvn package -DskipTests && java -jar target/commitdigest-0.1.0.jar

# 3. 打开
http://localhost:8080
```

## 配置项

| 环境变量 | 默认值 | 说明 |
|---|---|---|
| `LLM_BASE_URL` | `https://api.openai.com` | OpenAI 兼容网关地址 |
| `LLM_API_KEY` | — | 网关 API key |
| `LLM_MODEL` | `gpt-4o-mini` | 模型名（需支持 function calling） |
| `GITHUB_TOKEN` | 空 | GitHub PAT，配置后 API 限额 5000 次/小时 |
| `GITHUB_API_BASE` | `https://api.github.com` | GitHub API 地址 |
| `GITHUB_TRUST_ALL_CERTS` | `false` | 走本机反代（如 Watt Toolkit/Steam++）时设 `true` |
| `PORT` | `8080` | 服务端口 |

所有配置均从环境变量注入，**代码与配置文件中不含任何密钥**。

## Watt Toolkit（Steam++）用户

GitHub 直连不通的网络环境下，Steam++ 会把 `api.github.com` 反代到本机 `127.0.0.1:443`（自签证书）。做法：

1. 将 `127.0.0.1 api.github.com` 加入系统 hosts
2. 启动时设 `GITHUB_TRUST_ALL_CERTS=true`

（本仓库 `run-steam.sh` 已封装，root 权限下可直接 `./run-steam.sh`）

## 项目结构

```
src/main/java/io/github/yali58/commitdigest/
├── config/AgentConfig.java      # ChatClient + 系统提示词（Agent 行为定义）
├── gh/GithubClient.java         # GitHub REST 客户端（token 从环境变量注入）
├── tools/GithubTools.java       # 4 个 @Tool：用户资料 / 仓库列表 / 提交记录 / 仓库详情
└── web/DigestController.java    # POST /api/digest
src/main/resources/
├── application.yml              # 全部配置走环境变量
└── static/index.html            # 零依赖单文件 WebUI
```

## Agent 工作流

```
用户输入 @torvalds
   ↓
LLM 决策 → fetchUserProfile("torvalds")
   ↓
LLM 决策 → listUserRepos("torvalds", 10)
   ↓
LLM 决策 → fetchRecentCommits("torvalds", "linux", 7)   ← 按仓库依次调用
   ↓
LLM 汇总撰写 Markdown 周报 → 返回前端渲染
```

Spring AI 的 `ToolCallingManager` 负责整个工具调用循环：模型返回 tool-call → 框架执行工具 → 结果回填 → 模型继续，直到模型给出最终回答。

## License

MIT
