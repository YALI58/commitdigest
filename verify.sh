#!/usr/bin/env bash
# 对账脚本 — 评估报告的"无编造"证据链：
#   路径A：Java 评分引擎（服务 /api/debug/raw-stats，经 PersonaAnalyzer 拉取）
#   路径B：本脚本用 Python 独立重算（直调 GitHub API，与 Java 代码零共享）
#   两者数字一致 => 引擎无编造。任何不一致 => FAIL 并打印差异。
#
# 用法: ./verify.sh <username>   （默认 antfu）
# 依赖: curl + python3；GitHub 访问默认走 Watt Toolkit 本机反代（--resolve），可用 GH_CURL_OPTS 覆盖
set -euo pipefail
cd "$(dirname "$0")"

U="${1:-antfu}"
BASE="${SERVICE_BASE:-http://localhost:8199}"
GH_CURL_OPTS="${GH_CURL_OPTS:--s -k --resolve api.github.com:443:127.0.0.1}"

if ! curl -sf -m 5 "$BASE/api/health" > /dev/null; then
  echo "FAIL: 服务未启动 ($BASE)"; exit 2
fi

echo "== 路径A: Java 引擎 evidence =="
curl -sf -m 120 "$BASE/api/debug/raw-stats?username=$U" -o /tmp/verify-java.json
python3 -c "
import json; d = json.load(open('/tmp/verify-java.json'))
print('引擎:', json.dumps({k: d.get(k) for k in ['recentCommits','languageCount','totalStars','followers','activeDays','nightCommitRatio','topRepoConcentration','peakHour']}, ensure_ascii=False))"

echo "== 路径B: Python 独立重算（GitHub API）=="
GHT="${GITHUB_TOKEN:-}"
AUTH=(); [ -n "$GHT" ] && AUTH=(-H "Authorization: Bearer $GHT")

gh() { curl $GH_CURL_OPTS -sf -m 30 "${AUTH[@]}" "$@"; }

gh "https://api.github.com/users/$U" > /tmp/verify-user.json
gh "https://api.github.com/users/$U/repos?sort=pushed&per_page=30" > /tmp/verify-repos.json

python3 - "$U" <<'PYEOF'
import json, subprocess, sys
from datetime import datetime, timedelta, timezone
from collections import Counter

u = sys.argv[1]
user = json.load(open('/tmp/verify-user.json'))
repos = json.load(open('/tmp/verify-repos.json'))

languages, total_stars, probed = set(), 0, []
for r in repos:
    if r.get('language'): languages.add(r['language'])
    total_stars += r.get('stargazers_count') or 0
    if len(probed) < 4: probed.append(r['name'])

since = (datetime.now(timezone.utc) - timedelta(days=90)).strftime('%Y-%m-%dT%H:%M:%SZ')
hist, active, per_repo, total = Counter(), set(), {}, 0
import urllib.request, ssl
ctx = ssl.create_default_context(); ctx.check_hostname=False; ctx.verify_mode=ssl.CERT_NONE

def api(url):
    req = urllib.request.Request(url)
    tok = __import__('os').environ.get('GITHUB_TOKEN')
    if tok: req.add_header('Authorization', 'Bearer ' + tok)
    return json.load(urllib.request.urlopen(req, context=ctx, timeout=30))

# 走 curl 的代理参数与 python 不共享 —— 用 curl 子进程保持同一通道
import shlex
opts = shlex.split(__import__('os').environ.get('GH_CURL_OPTS', '-s -k --resolve api.github.com:443:127.0.0.1'))
def gh_json(url):
    cmd = ["curl"] + opts + ['-sf', '-m', '30']
    tok = __import__('os').environ.get('GITHUB_TOKEN')
    if tok: cmd += ['-H', 'Authorization: Bearer ' + tok]
    cmd.append(url)
    return json.loads(subprocess.check_output(cmd))

for r in probed:
    commits = gh_json(f"https://api.github.com/repos/{u}/{r}/commits?since={since}&per_page=100")
    per_repo[r] = len(commits); total += len(commits)
    for c in commits:
        d = c.get('commit', {}).get('author', {}).get('date', '')
        if d:
            t = datetime.fromisoformat(d)
            hist[t.hour] += 1
            active.add(t.date().isoformat())

night = sum(hist[h] for h in range(0, 6))
tot_h = sum(hist.values())
night_ratio = round(night * 100 / tot_h) if tot_h else 0
conc = round(max(per_repo.values()) * 100 / total) if total else 0
peak = max(hist, key=hist.get) if tot_h else None

mine = {
    'recentCommits': total,
    'languageCount': len(languages),
    'totalStars': total_stars,
    'followers': user.get('followers', 0),
    'activeDays': len(active),
    'nightCommitRatio': f"{night_ratio}%",
    'topRepoConcentration': f"{conc}%",
    'peakHour': f"{peak:02d}:00" if peak is not None else 'n/a',
}
json.dump(mine, open('/tmp/verify-py.json', 'w'))
print('重算:', json.dumps(mine, ensure_ascii=False))
PYEOF

echo "== 对账 =="
python3 - <<'PYEOF'
import json, sys
a = json.load(open('/tmp/verify-java.json'))
b = json.load(open('/tmp/verify-py.json'))
keys = ['recentCommits','languageCount','totalStars','followers','activeDays','nightCommitRatio','topRepoConcentration','peakHour']
bad = [(k, a.get(k), b.get(k)) for k in keys if a.get(k) != b.get(k)]
if bad:
    print("FAIL — 不一致项：")
    for k, x, y in bad: print(f"  {k}: 引擎={x} 重算={y}")
    sys.exit(1)
print(f"PASS — {len(keys)} 项指标全部一致（Java 引擎 = 独立重算，无编造）")
PYEOF
