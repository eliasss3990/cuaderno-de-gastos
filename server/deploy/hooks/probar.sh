#!/usr/bin/env bash
set -euo pipefail
docker exec cuaderno-server node dist/admin.js humo
