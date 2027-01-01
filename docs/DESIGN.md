# 设计文档 — GitPersona 电子人格鉴定机

> 个人 Agent 项目 · Java 17 + Spring Boot 4.2 + Spring AI 2.1 · 仓库 `YALI58/commitdigest`

## 1. 项目定位

自造选题的 Git 域 Agent：**开发者人格鉴定机（游戏）+ 图鉴问答 Agent（考核硬指标）** 双模式。
数据源为 GitHub 公开 API（真实 Git 数据），全部数字由确定性引擎计算，LLM 只负责"人格表达"。

## 2. 架构

```
┌─ WebUI（单文件 HTML，canvas 雷达/作息钟/徽章墙/CRT 层）─┐
│                                                        │
│  POST /api/persona          POST /api/chat             │
│  ┌──────────────┐  remember │ ┌──────────────────────┐ │
│  │ 鉴定模式      │──────────▶│ 对话模式              │ │
│  │ ChatClient   │  report   │ ChatService           │ │
│  │ .tools()     │           │ ①显式问题改写(指代消解) │ │
│  │ .entity()    │           │ ②ChatMemory 20轮      │ │
│  └──────┬───────┘           │ ③范围外硬拒答          │ │
│         │                   └──────────┬────────────┘ │
│  ┌──────▼───────────────────────────────▼────────────┐ │
│  │ 工具层（@Tool，LLM 可调用）                          │ │
│  │  PersonaTools: computeRadarScores / getLatestPersona│
│  │                fetchUserProfile / listUserRepos     │
│  │  CodexTools:   lookupTitle(TITLE-XXX 精确)          │
│  │                searchTitles(关键词) / rankSystem    │
│  │                / dimensionDefs                      │ │
│  └──────┬────────────────────────────────────────────┘ │
│  ┌──────▼────────────────────────────────────────────┐ │
│  │ 确定性引擎（LLM 无权修改）                           │ │
│  │  PersonaAnalyzer  六维评分 + 证据缓存(512 LRU)       │ │
│  │  RankEngine       八阶段位 SSS~E + 综合战力          │ │
│  │  TitleRegistry    60+ 称号图鉴（TITLE-001 编号化）    │ │
│  │  GithubClient     GitHub REST（token 环境变量注入）   │ │
│  └───────────────────────────────────────────────────┘ │
└────────────────────────────────────────────────────────┘
```

**核心原则：事实与创作分层。** 分数/评级/称号授予由 Java 引擎确定性计算并缓存；LLM 的
输出被引擎缓存覆盖校验（Controller 用 `engineScores` 替换 LLM 的 `scores`）；
数据源不可达时整局判定失败——**宁可失败，绝不编造**。

## 3. 关键设计决策

| 决策 | 理由 |
|---|---|
| 分数由代码算、文案由 LLM 写 | 数字必须可复现可对账（考核否决项：编造）；人格表达需要 LLM |
| 称号图鉴编号化（TITLE-001~） | 支撑"编号问题检索"考核点：精确命中而非模糊编造 |
| 显式问题改写（独立小调用） | "那专注深度呢"→"antfu 的专注深度…"；不依赖模型自觉，答辩可讲、日志可查 |
| 引擎分数覆盖 LLM 分数 | 实测 LLM 在工具失败时会编造合理数字骗过结构化校验（评估报告 §2.2） |
| JVM 级 hosts（-Djdk.net.hosts.file） | GitHub 访问走 Watt Toolkit 反代，免 root 不动系统 |
| 零依赖单文件 WebUI | 离线可跑，发给别人零门槛 |

## 4. 数据流与缓存一致性

- `PersonaAnalyzer.analyze()` 结果按 username（小写）缓存 512 条，Controller 直接取
  证据（不经过 LLM 转写），`/api/debug/raw-stats` 暴露原始统计供对账
- `rememberReport` 保存最近一次完整鉴定，`getLatestPersona` 工具让对话模式引用
  最新数字（禁止凭对话记忆复述旧数据）

## 5. 防线矩阵（对应考核一票否决项）

| 否决项 | 防线（三层） | 实测 |
|---|---|---|
| 库外问题编造 | ①系统提示词硬条款+固定话术 ②范围外无工具可调 ③冒烟用例入库 | ✅ 重庆天气→OUT OF RANGE |
| 编号检索不到 | ①图鉴 60+ 条 TITLE-001 编号化 ②lookupTitle 严格格式校验 ③未命中返回范围提示 | ✅ TITLE-001 命中 |
| 多轮追问丢指代 | ①独立改写模块（近6轮历史+新问→独立问题）②改写结果落日志 ③memory 20 轮 | ✅ "那专注深度呢"→"antfu 的专注深度" |
| Key 泄漏进 Git | ①全部配置走环境变量 ②application.yml 只有占位符 ③credential.helper 注入不落盘 | ✅ 仓库 grep 无 ghp_/sk- |

## 6. 风险与降级方案

| 风险 | 概率 | 降级方案 |
|---|---|---|
| LLM 网关不可用/限流 | 中 | `LLM_BASE_URL/KEY/MODEL` 三变量即可切换任何 OpenAI 兼容网关；模型要求仅"支持 function calling" |
| GitHub API 限流（匿名 60/h） | 中 | 配 `GITHUB_TOKEN` 提至 5000/h；引擎缓存 512 条降低重复拉取 |
| 公共镜像超时（gh-proxy 等） | 高 | `run-steam.sh` 走 Watt Toolkit 本机反代（实测 0.8s，最稳）；JVM hosts 免 root |
| GitHub 完全不可达 | 低 | 鉴定直接失败并明确报错（绝不带假数据出报告）；对话模式图鉴/评级问答不受影响（本地知识库） |
| LLM 幻觉 | 中 | 引擎分数硬覆盖 + entity() 强类型 + 数据源失败即判败（已实测拦截一次编造） |
| 演示现场网络故障 | 中 | 提前缓存一次鉴定结果（rememberReport），对话五幕全部可离知识库演示；README 附启动脚本与演示录像预案 |

## 7. 与考核案例池的关系

本题为**自造选题**：与案例池「项目周报巡检 Agent」同域（真实 Git 数据、数字与 git/GitHub
对账、结构化输出），但玩法自造（鉴定游戏 + 图鉴问答），覆盖考核全部否决项并有对账脚本
（`verify.sh`，8 项指标交叉验证）支撑"无编造"论证。
