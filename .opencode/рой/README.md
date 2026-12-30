# Рой агентов (`/рой`)

Всё для команды `/рой` в одной папке:

- `рой.md` — команда OpenCode `/рой`
- `swarm-worker.md` — агент-исполнитель с ограниченными правами
- `swarm-subagent.md` — ограниченный субагент, которого может запускать исполнитель

## Установка в проект

Скопируйте папку `рой` в `.opencode/рой` проекта и выполните из корня проекта:

```bash
mkdir -p .opencode/commands .opencode/agents
ln -sfn ../рой/рой.md .opencode/commands/рой.md
ln -sfn ../рой/swarm-worker.md .opencode/agents/swarm-worker.md
ln -sfn ../рой/swarm-subagent.md .opencode/agents/swarm-subagent.md
```

Если симлинки недоступны, скопируйте файлы:

```bash
cp .opencode/рой/рой.md .opencode/commands/рой.md
cp .opencode/рой/swarm-worker.md .opencode/agents/swarm-worker.md
cp .opencode/рой/swarm-subagent.md .opencode/agents/swarm-subagent.md
```

Либо запустите `./.opencode/рой/install.sh` из корня проекта — он скопирует файлы.
