#!/usr/bin/env bash
# Запуск обфускатора на jar: ./obfuscate.sh вход.jar выход.jar [флаги]
# Флаги: --no-strings (не шифровать строки), --no-const (не трогать числа), --keep-debug (оставить отладку)
#        --rename (переименовать свои классы), --pkg dev.wtfpolar (какой пакет переименовывать, можно несколько)
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
cd "$HERE"

if [ "$#" -lt 2 ]; then
  echo "использование: ./obfuscate.sh <вход.jar> <выход.jar> [--no-strings] [--no-const] [--keep-debug]" >&2
  exit 2
fi

JH="${JAVA_HOME:-C:/Users/PC/.jdks/temurin-21}"
if [ ! -f build/classes/dev/hope/obf/Main.class ]; then
  echo "Обфускатор не собран — собираю..."
  ./build.sh
fi

winpath() { cygpath -w "$1" 2>/dev/null || echo "$1"; }
CP="$(winpath "$HERE/build/classes")"
for f in "$HERE"/libs/*.jar; do CP="$CP;$(winpath "$f")"; done

IN="$(winpath "$1")"; OUT="$(winpath "$2")"; shift 2
"$JH/bin/java" -cp "$CP" dev.hope.obf.Main "$IN" "$OUT" "$@"
