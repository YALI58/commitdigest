#!/usr/bin/env bash
# Watt Toolkit (Steam++) 模式启动：
#   GitHub API 走本机 127.0.0.1:443 反代（hosts + 信任自签证书）
#   需要 root（写 hosts）
set -euo pipefail

HOSTS_LINE="127.0.0.1 api.github.com"
if ! grep -q "^${HOSTS_LINE}$" /etc/hosts; then
  echo "[steam] adding hosts entry: ${HOSTS_LINE}"
  echo "${HOSTS_LINE}" | sudo tee -a /etc/hosts > /dev/null
else
  echo "[steam] hosts entry already present"
fi

export GITHUB_TRUST_ALL_CERTS=true
export LLM_BASE_URL="${LLM_BASE_URL:-http://127.0.0.1:3425}"
export LLM_API_KEY="${LLM_API_KEY:-sk-local}"
export LLM_MODEL="${LLM_MODEL:-auto/qwen4-35b-a3b}"
export GITHUB_TOKEN="${GITHUB_TOKEN:-}"

JAR=target/commitdigest-0.1.0.jar
if [ ! -f "$JAR" ]; then
  mvn -q package -DskipTests
fi
exec java -jar "$JAR"
