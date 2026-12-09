#!/bin/sh
# Compile the application and package an executable JAR using vendored dependencies.
set -eu

project_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$project_dir"

for tool in javac jar; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "error: $tool is missing; install JDK 21 or later and add its bin directory to PATH." >&2
        exit 1
    fi
done

for dependency in lib/mysql-connector-j-26.10.0.jar lib/dotenv-java-3.2.0.jar lib/jline-3.30.17-jdk8.jar; do
    if [ ! -f "$dependency" ]; then
        echo "error: missing vendored dependency: $dependency" >&2
        exit 1
    fi
done

mkdir -p build
build_tmp=$(mktemp -d "$project_dir/build/.compile.XXXXXX")
trap 'rm -rf "$build_tmp"' EXIT
trap 'exit 1' HUP INT TERM
mkdir "$build_tmp/classes"

# --release ensures the output runs on Java 21, even when building with a newer JDK.
find src/main/java -type f -name '*.java' | sort > "$build_tmp/sources.txt"
javac --release 21 -encoding UTF-8 -cp 'lib/*' -d "$build_tmp/classes" @"$build_tmp/sources.txt"

# Manifest dependency paths are relative to build/gradebook.jar, not the terminal.
cat > "$build_tmp/MANIFEST.MF" <<'EOF'
Class-Path: ../lib/mysql-connector-j-26.10.0.jar ../lib/dotenv-java-3.2.0.jar ../lib/jline-3.30.17-jdk8.jar

EOF
jar --create --file "$build_tmp/gradebook.jar" --main-class Main \
    --manifest "$build_tmp/MANIFEST.MF" -C "$build_tmp/classes" .
# Package fixed report SQL with the application; never include .env or credentials.
jar --update --file "$build_tmp/gradebook.jar" -C resources .
mv "$build_tmp/gradebook.jar" build/gradebook.jar

echo 'Built build/gradebook.jar'
echo 'Run from the project directory: java -jar build/gradebook.jar'
