#!/usr/bin/env bash
# Прогон автотестов на свежем main: сборка, установка, JVM + инструментальные тесты.
# Запуск: .opencode/автотесты/autotests.sh --root <main_root>
# Корень main также можно задать переменной AUTOTESTS_ROOT.
# Все git/gradle/файловые операции выполняются в <main_root>.
set -u

PID_FILE="/tmp/opencode/autotests-emulator.pid"
EMULATOR_LOG="/tmp/opencode/autotests-emulator.log"
BUILD_LOG="/tmp/opencode/autotests-build.log"
INSTALL_LOG="/tmp/opencode/autotests-install.log"
JVM_LOG="/tmp/opencode/autotests-jvm.log"
ANDROID_LOG="/tmp/opencode/autotests-android.log"
STATUS_FILE="/tmp/opencode/autotests-status.txt"
PAYLOAD="ru.sugardiary.app"
APK_REL="app/build/outputs/apk/debug/app-debug.apk"

ROOT=""
ANDROID_SERIAL=""
EMU_PID=""
ADB=""
EMULATOR_BIN=""
CLEANUP_DONE=0

log() {
  printf '%s\n' "$*"
}

err() {
  printf '%s\n' "$*" >&2
}

usage() {
  err "Использование: $0 --root <main_root>"
}

tail_file() {
  local file="$1"
  local lines="${2:-40}"
  if [ -f "$file" ]; then
    err "--- последние строки $file ---"
    tail -n "$lines" "$file" >&2 || true
    err "--- конец $file ---"
  fi
}

cleanup() {
  if [ "$CLEANUP_DONE" = "1" ]; then
    return 0
  fi
  CLEANUP_DONE=1
  trap - EXIT INT TERM

  if [ -n "${ADB:-}" ] && [ -x "$ADB" ] && [ -n "${ANDROID_SERIAL:-}" ]; then
    "$ADB" -s "$ANDROID_SERIAL" emu kill >/dev/null 2>&1 || true
  fi

  if [ -f "$PID_FILE" ]; then
    local pid=""
    pid=$(cat "$PID_FILE" 2>/dev/null || true)
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      local i=0
      while [ "$i" -lt 15 ]; do
        kill -0 "$pid" 2>/dev/null || break
        sleep 1
        i=$((i + 1))
      done
      if kill -0 "$pid" 2>/dev/null; then
        kill -TERM "$pid" 2>/dev/null || true
        sleep 2
        if kill -0 "$pid" 2>/dev/null; then
          kill -KILL "$pid" 2>/dev/null || true
        fi
      fi
    fi
  fi

  if [ -n "${ROOT:-}" ] && [ -f "$ROOT/gradlew" ]; then
    (cd "$ROOT" && bash ./gradlew -p "$ROOT" --stop >/dev/null 2>&1) || true
  fi

  rm -f "$PID_FILE" "$EMULATOR_LOG" "$BUILD_LOG" "$INSTALL_LOG" "$JVM_LOG" "$ANDROID_LOG" 2>/dev/null || true
}

on_signal() {
  local code="$1"
  cleanup
  exit "$code"
}

trap cleanup EXIT
trap 'on_signal 130' INT
trap 'on_signal 143' TERM

fatal() {
  err "ОШИБКА: $*"
  exit 1
}

write_status() {
  mkdir -p /tmp/opencode 2>/dev/null || true
  {
    printf 'root=%s\n' "${ROOT:-}"
    printf 'serial=%s\n' "${ANDROID_SERIAL:-}"
    printf 'main_head=%s\n' "${MAIN_HEAD:-}"
    printf 'build_rc=%s\n' "${BUILD_RC:-}"
    printf 'install_rc=%s\n' "${INSTALL_RC:-}"
    printf 'jvm_rc=%s\n' "${JVM_RC:-}"
    printf 'android_rc=%s\n' "${ANDROID_RC:-}"
    printf 'emulator_lost=%s\n' "${EMULATOR_LOST:-0}"
    printf 'jvm_results=%s\n' "${ROOT}/app/build/test-results/testDebugUnitTest"
    printf 'android_results=%s\n' "${ROOT}/app/build/outputs/androidTest-results/connected/debug"
  } >"$STATUS_FILE" 2>/dev/null || true
}

# --- Разбор аргументов ---
while [ "$#" -gt 0 ]; do
  case "$1" in
    --root)
      [ "$#" -ge 2 ] || { usage; exit 2; }
      ROOT="$2"
      shift 2
      ;;
    --root=*)
      ROOT="${1#--root=}"
      shift
      ;;
    -h|--help)
      usage
      exit 0
      ;;
    *)
      err "ОШИБКА: неизвестный аргумент: $1"
      usage
      exit 2
      ;;
  esac
done

if [ -z "$ROOT" ] && [ -n "${AUTOTESTS_ROOT:-}" ]; then
  ROOT="$AUTOTESTS_ROOT"
fi
if [ -z "$ROOT" ]; then
  err "ОШИБКА: не указан корень main (--root <main_root> или AUTOTESTS_ROOT)"
  usage
  exit 2
fi
if [ ! -d "$ROOT" ]; then
  fatal "каталог main не найден: $ROOT"
fi
ROOT=$(cd "$ROOT" && pwd -P) || fatal "не удалось определить путь main: $ROOT"
[ -f "$ROOT/gradlew" ] || fatal "в $ROOT нет gradlew"
[ -f "$ROOT/local.properties" ] || true

mkdir -p /tmp/opencode 2>/dev/null || fatal "не удалось создать /tmp/opencode"

# --- Проверка ветки и чистоты main ---
branch=$(git -C "$ROOT" symbolic-ref --short -q HEAD 2>/dev/null || true)
if [ "$branch" != "main" ]; then
  fatal "основная копия не на main ($ROOT, ветка: ${branch:-detached})"
fi

dirty=$(git -C "$ROOT" status --porcelain --untracked-files=no 2>/dev/null || true)
if [ -n "$dirty" ]; then
  err "Изменённые файлы в main:"
  printf '%s\n' "$dirty" >&2
  fatal "в main есть незакоммиченные изменения"
fi

# --- Обновление main ---
if ! git -C "$ROOT" fetch origin >/dev/null 2>&1; then
  fatal "не удалось выполнить git fetch origin"
fi
if ! git -C "$ROOT" pull --ff-only origin main >/dev/null 2>&1; then
  fatal "не удалось обновить main (pull --ff-only origin main)"
fi
MAIN_HEAD=$(git -C "$ROOT" rev-parse --short HEAD 2>/dev/null || true)
log "main обновлён: $MAIN_HEAD"

# --- ANDROID_HOME и PATH ---
if [ -z "${ANDROID_HOME:-}" ] && [ -f "$ROOT/local.properties" ]; then
  sdk_dir=$(grep -E '^sdk\.dir=' "$ROOT/local.properties" 2>/dev/null | tail -n 1 | sed 's/^sdk\.dir=//' || true)
  if [ -n "$sdk_dir" ]; then
    ANDROID_HOME="$sdk_dir"
  fi
fi
if [ -z "${ANDROID_HOME:-}" ] && [ -n "${ANDROID_SDK_ROOT:-}" ]; then
  ANDROID_HOME="$ANDROID_SDK_ROOT"
fi
if [ -z "${ANDROID_HOME:-}" ]; then
  fatal "не задан ANDROID_HOME (нет sdk.dir в local.properties и переменной окружения)"
fi
export ANDROID_HOME
export PATH="$PATH:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator"

if [ -x "$ANDROID_HOME/platform-tools/adb" ]; then
  ADB="$ANDROID_HOME/platform-tools/adb"
else
  ADB=$(command -v adb 2>/dev/null || true)
fi
[ -n "$ADB" ] && [ -x "$ADB" ] || fatal "adb не найден в $ANDROID_HOME/platform-tools"
if [ -x "$ANDROID_HOME/emulator/emulator" ]; then
  EMULATOR_BIN="$ANDROID_HOME/emulator/emulator"
else
  EMULATOR_BIN=$(command -v emulator 2>/dev/null || true)
fi
[ -n "$EMULATOR_BIN" ] && [ -x "$EMULATOR_BIN" ] || fatal "emulator не найден в $ANDROID_HOME/emulator"

# --- Эмулятор ---
existing_serial=$("$ADB" devices 2>/dev/null | awk 'NR > 1 && $2 == "device" && $1 ~ /^emulator-/ { print $1; exit }')
if [ -n "$existing_serial" ]; then
  ANDROID_SERIAL="$existing_serial"
  rm -f "$PID_FILE" 2>/dev/null || true
  log "используется уже запущенный эмулятор: $ANDROID_SERIAL"
else
  rm -f "$PID_FILE" "$EMULATOR_LOG" 2>/dev/null || true
  nohup "$EMULATOR_BIN" -avd sugardiary -no-audio >"$EMULATOR_LOG" 2>&1 &
  EMU_PID=$!
  printf '%s\n' "$EMU_PID" >"$PID_FILE"
  log "эмулятор запущен: PID $EMU_PID"
fi
export ANDROID_SERIAL

deadline=$((SECONDS + 300))
if [ -z "${ANDROID_SERIAL:-}" ]; then
  while [ "$SECONDS" -lt "$deadline" ]; do
    ANDROID_SERIAL=$("$ADB" devices 2>/dev/null | awk 'NR > 1 && $2 == "device" && $1 ~ /^emulator-/ { print $1; exit }')
    if [ -n "$ANDROID_SERIAL" ]; then
      break
    fi
    if [ -n "$EMU_PID" ] && ! kill -0 "$EMU_PID" 2>/dev/null; then
      tail_file "$EMULATOR_LOG" 40
      fatal "эмулятор завершился при запуске"
    fi
    sleep 2
  done
  if [ -z "${ANDROID_SERIAL:-}" ]; then
    tail_file "$EMULATOR_LOG" 40
    fatal "эмулятор не запустился: не появилось устройство emulator-* за 300 с"
  fi
  export ANDROID_SERIAL
fi

booted=0
while [ "$SECONDS" -lt "$deadline" ]; do
  boot_completed=$("$ADB" -s "$ANDROID_SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r\n' || true)
  if [ "$boot_completed" = "1" ]; then
    booted=1
    break
  fi
  if [ -n "$EMU_PID" ] && ! kill -0 "$EMU_PID" 2>/dev/null; then
    tail_file "$EMULATOR_LOG" 40
    fatal "эмулятор завершился во время загрузки"
  fi
  sleep 2
done
if [ "$booted" != "1" ]; then
  tail_file "$EMULATOR_LOG" 40
  fatal "эмулятор не запустился: sys.boot_completed не стал 1 за отведённое время"
fi
log "эмулятор готов: $ANDROID_SERIAL"

# --- Сборка ---
"$ROOT/gradlew" -p "$ROOT" assembleDebug assembleDebugAndroidTest >"$BUILD_LOG" 2>&1
BUILD_RC=$?
if [ "$BUILD_RC" -ne 0 ]; then
  tail_file "$BUILD_LOG" 60
  write_status
  fatal "сборка не удалась (assembleDebug assembleDebugAndroidTest, код $BUILD_RC)"
fi
log "сборка успешна"

# --- Установка как в первый раз ---
"$ADB" -s "$ANDROID_SERIAL" uninstall "$PAYLOAD" >/dev/null 2>&1 || true
"$ADB" -s "$ANDROID_SERIAL" install -r "$ROOT/$APK_REL" >"$INSTALL_LOG" 2>&1
INSTALL_RC=$?
if [ "$INSTALL_RC" -ne 0 ]; then
  tail_file "$INSTALL_LOG" 40
  write_status
  fatal "не удалось установить APK (код $INSTALL_RC)"
fi
installed_path=$("$ADB" -s "$ANDROID_SERIAL" shell pm path "$PAYLOAD" 2>/dev/null | tr -d '\r' || true)
if [ -z "$installed_path" ]; then
  write_status
  fatal "пакет $PAYLOAD не найден после установки"
fi
log "APK установлен: $installed_path"

# --- Освобождение ресурсов перед тестами ---
# Останавливаем демон сборки, чтобы тесты шли без него в памяти.
( cd "$ROOT" && bash ./gradlew -p "$ROOT" --stop >/dev/null 2>&1 ) || true
log "Gradle-демон остановлен перед тестами"

# --- Очистка старых отчётов ---
rm -rf "$ROOT/app/build/test-results" "$ROOT/app/build/outputs/androidTest-results"

# --- Тесты (коды возврата не прерывают остальные шаги) ---
"$ROOT/gradlew" -p "$ROOT" --no-daemon testDebugUnitTest --continue >"$JVM_LOG" 2>&1
JVM_RC=$?

"$ROOT/gradlew" -p "$ROOT" --no-daemon connectedDebugAndroidTest --continue >"$ANDROID_LOG" 2>&1
ANDROID_RC=$?

EMULATOR_LOST=0
emulator_state=$("$ADB" -s "$ANDROID_SERIAL" get-state 2>/dev/null | tr -d '\r\n' || true)
if [ "$emulator_state" != "device" ]; then
  EMULATOR_LOST=1
fi

write_status

log "AUTOTESTS_RESULT build_rc=$BUILD_RC install_rc=$INSTALL_RC jvm_rc=$JVM_RC android_rc=$ANDROID_RC main_head=$MAIN_HEAD"
log "JVM результаты: $ROOT/app/build/test-results/testDebugUnitTest"
log "Android результаты: $ROOT/app/build/outputs/androidTest-results/connected/debug"
if [ "$JVM_RC" -ne 0 ]; then
  tail_file "$JVM_LOG" 40
fi
if [ "$ANDROID_RC" -ne 0 ]; then
  tail_file "$ANDROID_LOG" 40
fi
if [ "${EMULATOR_LOST:-0}" = "1" ]; then
  err "ОШИБКА: эмулятор $ANDROID_SERIAL потерян во время инструментальных тестов (вероятно, нехватка памяти хоста)"
  exit 1
fi
exit 0
