#!/usr/bin/env bash
# Records the sample app on a running emulator or device: tools/record_showcase.sh <label>
set -euo pipefail
label="${1:?usage: record_showcase.sh <label>}"
bash gradlew :sample:installDebug
adb shell am start -W -n io.github.liquidglass.sample/.MainActivity --ez autoplay true
sleep 3
adb shell screenrecord --time-limit 12 --bit-rate 12000000 /sdcard/showcase.mp4
adb pull /sdcard/showcase.mp4 "showcase-api-${label}.mp4"
