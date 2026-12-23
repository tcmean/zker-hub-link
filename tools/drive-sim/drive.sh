#!/usr/bin/env bash
# Drives a road of a map on the emulator and says whether the app showed the right limits and camera alerts. See README.md.
exec node --max-old-space-size=4096 "$(dirname "$0")/drive.mjs" "$@"
