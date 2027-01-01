#!/usr/bin/env bash
# Watt Toolkit (Steam++) 模式启动 — 免 root：
#   JVM 级 hosts（-Djdk.net.hosts.file）把 api.github.com 指向 Steam++ 本机反代 127.0.0.1:443，
#   自签证书由 GITHUB_TRUST_ALL_CERTS=true 处理，不动 /etc/hosts。
set -euo pipefail
cd "$(dirname "$0")"

export GITHUB_API_BASE="https://api.github.com"
export GITHUB_TRUST_ALL_CERTS=true
export LLM_BASE_URL="${LLM_BASE_URL:-http://127.0.0.1:3425}"
export LLM_API_KEY="${LLM_API_KEY:-sk-local}"
export LLM_MODEL="${LLM_MODEL:-auto/qwen4-35b-a3b}"
export GITHUB_TOKEN="${GITHUB_TOKEN:-}"

JAR=target/commitdigest-0.1.0.jar
if [ ! -f "$JAR" ]; then
  mvn -q package -DskipTests
fi
exec java -Djdk.net.hosts.file="$(pwd)/local.hosts" -jar "$JAR"
