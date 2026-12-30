#!/usr/bin/env bash
set -euo pipefail

bundle_dir="$(cd "$(dirname "$0")" && pwd)"
project_root="${1:-.}"
target_commands="$project_root/.opencode/commands"
target_agents="$project_root/.opencode/agents"

mkdir -p "$target_commands" "$target_agents"
cp "$bundle_dir/рой.md" "$target_commands/рой.md"
cp "$bundle_dir/swarm-worker.md" "$target_agents/swarm-worker.md"
cp "$bundle_dir/swarm-subagent.md" "$target_agents/swarm-subagent.md"

echo "Установлено: $target_commands/рой.md, $target_agents/swarm-worker.md, $target_agents/swarm-subagent.md"
