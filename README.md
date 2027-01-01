# GitPersona

开发者人格鉴定机 —— 输入 GitHub 用户名，Agent 拉取近 90 天真实提交数据，计算六维属性与段位评级，授予本命称号；附**图鉴问答对话模式**（编号检索 / 多轮追问 / 范围外拒答）。

Spring Boot + Spring AI 的 tool-calling agent：**确定性评分引擎 + LLM 人格解说**，分数由代码计算、绝不编造（`verify.sh` 双路对账验证）；称号与锐评由模型基于真实证据撰写。

## 文档

| 文档 | 内容 |
|---|---|
| [docs/DESIGN.md](docs/DESIGN.md) | 架构、设计决策、防线矩阵、**风险与降级方案** |
| [docs/EVALUATION.md](docs/EVALUATION.md) | 对账验证、问题定位案例、否决项冒烟、复现命令 |
| [docs/DEMO.md](docs/DEMO.md) | 演示五幕剧本（含风险预案） |
| [DEVLOG.md](DEVLOG.md) | 开发日志（时间线 + 决策 + 坑） |

## 对话模式（/api/chat）

```bash
curl -s -X POST localhost:8080/api/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"demo","message":"TITLE-001 是什么称号？"}'
```

- **编号检索**：称号图鉴 60+ 条全部 `TITLE-XXX` 编号化，`lookupTitle` 精确命中
- **多轮追问**：显式问题改写模块消解指代——「那专注深度呢？」→「antfu 的专注深度…」
  （响应里的 `rewritten` 字段即改写结果，过程可查）
- **范围外拒答**：无工具可核查的问题（天气/新闻等）一律 `OUT OF RANGE`，绝不编造

## 六维人格

| 维度 | 数据来源 |
|---|---|
| 产出力 throughput | 近 90 天 commit 总量 |
| 专注深度 depth | 主力仓库提交集中度 + 账号年龄 |
| 技术广度 breadth | 仓库语言种类数 |
| 影响力 impact | followers + stars（对数） |
| 夜行指数 nightOwl | 凌晨 0–6 点提交占比 |
| 节奏稳定 consistency | 活跃天数覆盖率 |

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
| `GITHUB_API_BASE` | `https://api.github.com` | GitHub API 地址（可配镜像） |
| `GITHUB_TRUST_ALL_CERTS` | `false` | 走本机反代（如 Watt Toolkit/Steam++）时设 `true` |
| `PORT` | `8080` | 服务端口 |

所有配置均从环境变量注入，**代码与配置文件中不含任何密钥**。

## Watt Toolkit（Steam++）用户

GitHub 直连不通的网络环境下，Steam++ 会把 `api.github.com` 反代到本机 `127.0.0.1:443`（自签证书）。`run-steam.sh` 已封装：**免 root**，通过 JVM 级 hosts（`-Djdk.net.hosts.file=local.hosts`）把解析限定在本进程内，不动系统 `/etc/hosts`：

```bash
./run-steam.sh
```

要求 Watt Toolkit 已开启并勾选 GitHub 加速。也可把 `GITHUB_API_BASE` 指向 `https://gh-proxy.com/https://api.github.com` 之类的 API 镜像前缀（公共镜像偶尔限流/超时，本机反代更稳）。

## 玩法

输入任意 GitHub 用户名（自己、朋友、torvalds 都行）：

1. **开机自检** — Agent 拉取该用户近 90 天公开提交、仓库、语言数据
2. **六维属性面板** — 产出力 / 专注深度 / 技术广度 / 影响力 / 夜行指数 / 节奏稳定，确定性评分引擎计算，LLM 无权修改
3. **作息钟** — 24 小时提交分布直方图，洋红格是凌晨的战果（真数据）
4. **本命称号** — 按属性形状授予（传说/史诗/稀有/普通四档，60+ 称号库）+ AI 专属称号
5. **战利品箱** — 一次鉴定解锁多枚徽章
6. **终幕判词** — 鉴定机毒舌总结 + 可复制的战报文案

事实与创作分层：分数与作息钟由代码计算，称号与锐评由 LLM 基于真实证据撰写。数据源不可达时整局判定失败（绝不编造分数）。

## 项目结构

```
src/main/java/io/github/yali58/commitdigest/
├── config/AgentConfig.java        # ChatClient + 鉴定师系统提示词
├── gh/GithubClient.java           # GitHub REST 客户端（token 从环境变量注入）
├── persona/PersonaAnalyzer.java   # 六维评分引擎（确定性公式，纯 Java）
├── persona/PersonaReport.java     # Agent 结构化输出（record）
├── tools/PersonaTools.java        # @Tool：computeRadarScores / fetchUserProfile / listUserRepos
└── web/PersonaController.java     # POST /api/persona
src/main/resources/
├── application.yml                # 全部配置走环境变量
└── static/index.html              # 零依赖单文件 WebUI（canvas 雷达图动画）
```

## Agent 工作流

```
玩家输入 @torvalds
   ↓
LLM 决策 → computeRadarScores("torvalds")
             └→ 评分引擎：拉资料+仓库+commits → 算六维分数 + 证据
   ↓
LLM（可选再调 fetchUserProfile / listUserRepos 丰富细节）
   ↓
结构化输出：称号 + 六维锐评 + 灵魂评语 + 分享文案
   ↓
前端：雷达图动画展开 + 分数滚动 + 称号揭晓
```

分数与证据由 `PersonaAnalyzer` 确定性计算（LLM 不可修改），人格表达由 LLM 撰写 —— **事实与创作分层**，这是本项目最核心的 agent 设计。

## License

MIT
