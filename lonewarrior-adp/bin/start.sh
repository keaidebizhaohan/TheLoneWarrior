#!/usr/bin/env bash
set -e
SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
source "${SCRIPT_DIR}/config.sh"
JAR_FILE="$(ls "${SCRIPT_DIR}/../lonewarrior-adp-biz/lonewarrior-adp-biz-start/target/"*.jar | head -n 1)"
nohup java -jar "${JAR_FILE}" --spring.profiles.active="${ACTIVE_PROFILE}" --server.port="${APP_PORT}" > "${APP_NAME}.out" 2>&1 &
echo $! > "${SCRIPT_DIR}/app.pid"
echo "Started ${APP_NAME} (PID=$(cat "${SCRIPT_DIR}/app.pid"))"
