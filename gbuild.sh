#!/bin/bash
set -euo pipefail
cd /home/claude/apk
python3 prep.py
export ANDROID_HOME=/opt/sdk
/opt/gradle-8.11.1/bin/gradle -q --no-daemon --max-workers=1 assembleRelease 2>&1 | grep -v "_JAVA_OPTIONS\|JAVA_TOOL_OPTIONS" || true
A=build/outputs/apk/release/LittleLight-release.apk
[ -f $A ] || A=$(ls build/outputs/apk/release/*.apk | head -1)
/opt/sdk/build-tools/35.0.1/apksigner verify --print-certs $A | grep -E "SHA-1|Signer #1 certificate DN" ; ls -la $A
