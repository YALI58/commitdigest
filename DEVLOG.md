# DEVLOG — 开发日志

> 格式：日期 | 里程碑 | 做了什么 | 关键决策/坑

## 2026-12-31 | M0 立项

- 定题：课程作业原题"旅行规划 Agent"换成自造选题，选定「Git 周报 Agent」（Git 域、
  真实数据源、工具调用循环清晰）
- 技术选型：Java 17 + Spring Boot 4.2 + Spring AI 2.1（本地 .m2 全套缓存，离线可编）
- 环境验证：GitHub token 有效（YALI58）；magpie 网关 127.0.0.1:3425 OpenAI 兼容可用；
  Maven Central 通
- **坑**：pkill -f 匹配到自身命令行导致启动脚本"静默失败"——用 `[c]ommitdigest` 正则技巧规避

## 2027-01-01 | M1 工具层 + M2 鉴定模式

- 4 个 @Tool（用户资料/仓库列表/提交记录/仓库详情）+ ChatClient 中文系统提示词
- **发现 GitHub API 访问需要通道**：直连超时 → 实测 gh-proxy.org 镜像可代理 API（URL 前缀法），
  同时保留 Watt Toolkit 反代方案（run-steam.sh）
- 端到端跑通：torvalds 30s 出周报，数据真实（7.5 合并窗口）
- **坑 1**：Spring RestClient baseUrl+uri 拼接会把镜像前缀里的 `https://` 规范化成单斜杠
  → 改 URI.create 显式构造
- **坑 2**：gh-proxy 镜像周期性连接超时 → 服务加镜像可切换（GITHUB_API_BASE），默认推荐本机反代

## 2027-01-01 | M2.5 转型游戏化

- 用户需求：玩法改为游戏。四个方向里选定「开发者人格鉴定」（用户点名要六维雷达图）
- 设计定案：**事实与创作分层**——六维分数由 Java 确定性引擎算（LLM 无权改），称号与锐评
  由 LLM 基于真实证据写
- PersonaAnalyzer 六维公式 + PersonaReport 结构化输出（entity()）+ 全新游戏 UI（canvas 雷达）
- **重大 bug（对账思想诞生）**：夜行/稳定两维恒 0——引擎读原始 API 顶层 date 字段
  （真实位置 commit.author.date 嵌套）。且 LLM 把 0 分圆成"作息健康"的幻觉解释，掩盖了 bug。
  教训：恒定值要怀疑解析层，不能信模型解释 → 记忆卡
- 称号系统：TitleRegistry 60+ 称号四档稀有度 + 组合隐藏称号；AI 专属称号双轨
- 评级体系：RankEngine 八阶（SSS~E）+ 综合战力 POWER（六维加权）
- 街机化重做 UI：CRT 层/开机画面/抽卡揭晓/作息钟（24h 提交直方图真数据）/徽章墙/打字机；
  prefers-reduced-motion 全回退；动效 steps() 节奏
- **对账初版**：写 verify.sh 交叉对账（Java 引擎 vs Python 独立重算）→ 首跑 FAIL 抓出
  两个真 bug：totalStars 字段名错误（读 compact 后的 key，实际透传原始 map）；
  since 窗口截断口径与重算脚本差 12h。修复后 8 项全 PASS

## 2027-01-01 | M3 对齐考核（GitPersona 2.0）

- 对照考核一票否决项补齐四防线：
  1. 编号检索：称号图鉴 60+ 条编号化 TITLE-001~，CodexTools 四工具（精确查/关键词/评级体系/维度口径）
  2. 多轮指代：POST /api/chat，MessageWindowChatMemory(20) + **显式问题改写模块**
     （近 6 轮历史+新问 → 独立问题，独立小调用可展示可查）
  3. 库外拒答：系统提示词硬条款 + 固定话术 OUT OF RANGE
  4. Key 管理：全程环境变量（git 历史亦无泄漏，credential.helper 注入不落盘）
- **Spring AI 2.1 API 坑**：MessageChatMemoryAdvisor 在 client.advisor 包（非 chat.memory），
  Builder 无 conversationId()——会话 ID 走 advisor param(ChatMemory.CONVERSATION_ID, sid)
- 三幕冒烟全过：TITLE-001 命中 / "那专注深度呢"改写成功 / 重庆天气拒答
- verify.sh 修复并 PASS（8 项指标一致）
- 文档三件套：docs/DESIGN.md（含 §6 风险与降级）/ docs/EVALUATION.md（含 3 个定位问题案例）/
  docs/DEMO.md（五幕剧本）；README 补对话模式

## 待办 / 已知边界

- 超高频账号（>400 commits/90d）受 GitHub 单页 100 条限制，分数有截断偏差（README 已注明）
- 飞书 webhook 推送（案例加分项）：本题为自造选题未实现，若需补齐预计 0.5 天
  （结构化报告已有，加一个 HTTP POST 模块即可）
- 可选：把 verify.sh 输出接入评估报告自动刷新
