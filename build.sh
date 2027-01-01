#!/usr/bin/env bash
# 本地构建（当前平台）
set -e
cd "$(dirname "$0")"

echo "==> 编译并打包"
./gradlew :packageDistributionForCurrentOS

echo ""
echo "✓ 产物：build/compose/binaries/main/"
