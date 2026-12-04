#!/bin/sh
# Build and run JUnit 5 integration tests against a separate, disposable Docker database.
set -eu

project_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
cd "$project_dir"
junit_jar=tests/lib/junit-platform-console-standalone-1.11.4.jar

if [ ! -f "$junit_jar" ]; then
    echo "error: missing vendored JUnit runner: $junit_jar" >&2
    exit 1
fi
if [ ! -f .env ]; then
    echo 'error: create .env from .env.example and set both database passwords first.' >&2
    exit 1
fi
if ! command -v docker >/dev/null 2>&1; then
    echo 'error: install/start Docker Desktop to run the integration tests.' >&2
    exit 1
fi

./build.sh
rm -rf build/test-classes build/test-reports
mkdir -p build/test-classes
find src/test/java -type f -name '*.java' | sort > build/test-sources.txt
javac --release 21 -encoding UTF-8 -cp "build/gradebook.jar:lib/*:$junit_jar" \
    -d build/test-classes @build/test-sources.txt

# A process-specific project and dynamically assigned port avoid the normal database.
test_project="cs410-junit-$$"
# Preserve JUnit/startup failures while cleaning up only this run's containers and data.
cleanup() {
    test_exit=$?
    trap - EXIT
    if ! MYSQL_PORT=0 docker compose -p "$test_project" down --volumes; then
        echo "error: could not clean up test project $test_project" >&2
        if [ "$test_exit" -eq 0 ]; then test_exit=1; fi
    fi
    exit "$test_exit"
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM

MYSQL_PORT=0 docker compose -p "$test_project" up -d --wait --wait-timeout 180 mysql
binding=$(MYSQL_PORT=0 docker compose -p "$test_project" port mysql 3306)
test_port=${binding##*:}
DB_TEST_URL="jdbc:mysql://127.0.0.1:${test_port}/university?allowPublicKeyRetrieval=true&useSSL=false"
DB_URL=$DB_TEST_URL
export DB_TEST_URL DB_URL

java -cp "$junit_jar:build/test-classes:build/gradebook.jar:lib/*" \
    org.junit.platform.console.ConsoleLauncher execute \
    --scan-class-path=build/test-classes --include-engine=junit-jupiter \
    --fail-if-no-tests --disable-ansi-colors --reports-dir=build/test-reports
