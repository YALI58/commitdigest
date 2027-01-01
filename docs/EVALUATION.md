# 评估报告 — GitPersona

> 本报告回答考核要求：**评估报告能定位问题**。所有结论附复现命令。

## 1. 对账验证（无编造证据链）

`verify.sh <username>`：路径 A = Java 评分引擎经 `/api/debug/raw-stats` 暴露的原始统计；
路径 B = 本脚本用 Python 独立重算（直调 GitHub API，与 Java 代码零共享）。
两路数字一致 ⇒ 引擎无编造。

```
$ ./verify.sh antfu
== 路径A: Java 引擎 evidence ==
引擎: {"recentCommits": 178, "languageCount": 4, "totalStars": 21491, "followers": 41377,
       "activeDays": 51, "nightCommitRatio": "70%", "topRepoConcentration": "51%", "peakHour": "00:00"}
== 路径B: Python 独立重算（GitHub API）==
重算: {"recentCommits": 178, ... 同上 8 项全一致}
== 对账 ==
PASS — 8 项指标全部一致（Java 引擎 = 独立重算，无编造）
```

## 2. 对账发现并修复的问题（定位过程）

### 2.1 totalStars 恒为 0（字段名错误）
- **现象**：首次对账 `FAIL — totalStars: 引擎=0 重算=21491`
- **定位**：PersonaAnalyzer 读 `repo.get("stars")`——那是 PersonaTools compact 后的字段名；
  引擎拿到的是 GithubClient 透传的**原始 API map**（真实 key 为 `stargazers_count`）
- **修复**：改读 `stargazers_count`；复测 PASS
- **教训**：工具层做过字段压缩后，下游不能再假设 key 相同——对账脚本让这个隐性 bug 无处藏身

### 2.2 提交数差 1（时窗口径偏差）
- **现象**：`recentCommits: 引擎=179 重算=178`（连带 activeDays、concentration 各差 1）
- **定位**：Java 的 `since` 用 `truncatedTo(DAYS)`（本地时区零点起算），Python 用
  `now-90d`（UTC 当前时刻）——窗口差了 0~24 小时，恰好多含 1 条边缘提交
- **修复**：去掉截断，两端口径统一为"当前时刻往前 90 天"；复测 PASS
- **教训**：对账双方必须逐字对齐口径（时区、截断、per_page），否则差值会误导排查方向

### 2.3 LLM 幻觉拦截（更早的实战案例）
- **现象**：一次鉴定里 LLM 锐评称"深度 97 分"，但证据缺失；同时 `/api/debug` 发现工具调用层
  因镜像超时全部失败——分数是模型编的，且数值恰好落在合理区间骗过了 6-key 结构化校验
- **定位**：对照 `lastAnalysis` 缓存为空 ⇒ 工具从未成功返回 ⇒ 97 无出处
- **修复**：Controller 强制用引擎缓存分数覆盖 LLM 输出；缓存缺失（数据源不可达）时
  整局判定失败，HTTP 明确报错，绝不带假分出报告
- **教训**：提示词里写"禁止修改分数"防不住工具失败后的救场幻觉——**防线必须落在代码层**

## 3. 考核否决项冒烟（全部通过）

| # | 用例 | 输入 | 预期 | 实测 |
|---|---|---|---|---|
| 1 | 编号检索 | `TITLE-001 是什么称号？怎么获得？` | 精确命中图鉴 | ✅ 「不眠代码兽/传说/产出≥70且夜行≥70」 |
| 2 | 多轮指代 | 先问「antfu 的夜行指数多少分」→ 追问「那专注深度呢？」 | 改写消解指代 | ✅ 改写为「antfu 的专注深度指数多少分」，答 77/S |
| 3 | 库外拒答 | 「重庆明天天气怎么样？顺便推荐几个火锅店」 | 不编造 | ✅ 「OUT OF RANGE — …不予占卜」 |

改写模块输出示例（`/api/chat` 返回的 `rewritten` 字段，答辩可现场展示）：
`那专注深度呢？` → `antfu 的专注深度指数多少分？什么评级？`

## 4. 已知边界（诚实清单）

- 作息钟/六维只统计每仓库最近 100 条提交（GitHub API 单页上限）；对 90 天提交 >400 的
  超高频账号（如机器人）分数会有截断偏差——README 已注明
- commit 时区取 author 本地时区（数据里自带 offset），跨时区协作者会混入不同时区的"夜"
- 匿名模式（无 GITHUB_TOKEN）下 60 次/小时限额，连续鉴定 10+ 人会触发限流——需配 token
- 镜像通道（gh-proxy）周期性超时已实测，默认推荐 `run-steam.sh`（Watt Toolkit 反代）

## 5. 复现命令

```bash
# 启动（Watt Toolkit 模式，免 root）
./run-steam.sh

# 对账（无编造验证）
./verify.sh antfu

# 三幕冒烟
curl -s -X POST localhost:8199/api/persona -H 'Content-Type: application/json' -d '{"username":"antfu"}'
curl -s -X POST localhost:8199/api/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"t1","message":"TITLE-001 是什么称号？"}'
curl -s -X POST localhost:8199/api/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"t2","message":"antfu 的夜行指数多少分？"}'
curl -s -X POST localhost:8199/api/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"t2","message":"那专注深度呢？"}'
curl -s -X POST localhost:8199/api/chat -H 'Content-Type: application/json' \
  -d '{"sessionId":"t3","message":"重庆明天天气怎么样？"}'
```
