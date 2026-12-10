#!/usr/bin/env bash
# Сборка обфускатора Hope: находит ASM в кэше Gradle, компилирует исходники,
# кладёт зависимости в libs/. Запускать из любой папки.
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
cd "$HERE"

JH="${JAVA_HOME:-C:/Users/PC/.jdks/temurin-21}"
if [ ! -x "$JH/bin/javac" ]; then
  echo "Не нашёл JDK в $JH. Задай JAVA_HOME на JDK 17+." >&2
  exit 1
fi

# найти четыре jar ASM 9.x в кэше Gradle (берём самую свежую версию)
ASM_ROOT="$HOME/.gradle/caches/modules-2/files-2.1/org.ow2.asm"
mkdir -p libs
copied=0
for mod in asm asm-tree asm-commons asm-analysis; do
  jar="$(find "$ASM_ROOT/$mod" -name "$mod-*.jar" 2>/dev/null | grep -vE 'sources|javadoc' | sort -V | tail -1)"
  if [ -z "$jar" ]; then
    echo "Не нашёл $mod в кэше Gradle ($ASM_ROOT). Собери мод один раз, чтобы ASM скачался." >&2
    exit 1
  fi
  cp -f "$jar" "libs/$mod.jar"
  copied=$((copied+1))
done
echo "ASM: скопировано $copied jar в libs/"

# classpath для javac/java — Windows-пути с ';' (Git Bash /c/.. javac не понимает)
winlibs() {
  local out=""
  for f in "$HERE"/libs/*.jar; do
    local w; w="$(cygpath -w "$f" 2>/dev/null || echo "$f")"
    out="$out;$w"
  done
  echo "${out#;}"
}
CP="$(winlibs)"

mkdir -p build/classes
"$JH/bin/javac" -cp "$CP" -d build/classes src/dev/hope/obf/*.java
echo "Скомпилировано в build/classes"
echo "Готово. Запуск: ./obfuscate.sh <вход.jar> <выход.jar> [--no-strings] [--no-const] [--keep-debug] [--rename] [--pkg dev.wtfpolar]"
