#!/usr/bin/env bash
# PostToolUse-Hook (Edit|Write): kompiliert das Gradle-Modul der geänderten .java-Datei.
# Exit 0 = ok/übersprungen, Exit 2 = Compile-Fehler (stderr geht an Claude zurück).

input="$(cat)"

# file_path aus dem Hook-JSON lesen (ohne jq), Windows-Backslashes normalisieren
file="$(printf '%s' "$input" | grep -o '"file_path"[[:space:]]*:[[:space:]]*"[^"]*"' | head -n1 \
        | sed -E 's/^"file_path"[[:space:]]*:[[:space:]]*"(.*)"$/\1/' | sed 's#\\\\#/#g; s#\\#/#g')"

case "$file" in
  *.java) ;;
  *) exit 0 ;;
esac

project_dir="${CLAUDE_PROJECT_DIR:-$(pwd)}"
cd "$project_dir" || exit 0

# Ohne JDK nicht blockieren
if [ -z "$JAVA_HOME" ] && ! command -v java >/dev/null 2>&1; then
  echo "compile-module: kein JDK gefunden (JAVA_HOME/java fehlt) – Compile-Check übersprungen." >&2
  exit 0
fi

module=""
for m in bank-common girokonto-service kunden-service zahlungs-service admin-server; do
  case "$file" in
    */"$m"/*) module="$m"; break ;;
  esac
done
[ -z "$module" ] && exit 0

# Änderungen an bank-common betreffen alle Services
if [ "$module" = "bank-common" ]; then
  task="compileJava"
else
  task=":$module:compileJava"
fi
case "$file" in
  */src/test/*) task="${task%compileJava}compileTestJava" ;;
esac

output="$(./gradlew $task -q --console=plain 2>&1)"
status=$?

if [ $status -ne 0 ]; then
  {
    echo "Compile-Fehler nach Änderung an $file (./gradlew $task):"
    printf '%s\n' "$output" | grep -E 'error:|\.java:[0-9]+|FAILURE|What went wrong' | head -n 40
  } >&2
  exit 2
fi
exit 0
