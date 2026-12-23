#!/usr/bin/env bash
# 模拟器冒烟测试：装上 APK 实际跑一遍。着色器写错、素材生成崩溃这类问题
# 只有在安卓上运行才会暴露。用法：bash tools/ci/smoke.sh <apk>
set -euo pipefail
PKG=io.github.capsopasme.snowyhitch
APK="$1"
mkdir -p shots

shot() { adb exec-out screencap -p > "shots/$1.png"; echo "截图 $1"; }

check() {
  if adb logcat -d | grep -E "FATAL EXCEPTION|ANR in $PKG" ; then
    adb logcat -d | grep -A40 "FATAL EXCEPTION" | head -80
    echo "::error::应用崩溃（$1）"
    exit 1
  fi
  adb shell pidof "$PKG" > /dev/null || { echo "::error::应用进程不见了（$1）"; exit 1; }
}

adb install "$APK"
adb shell settings put secure immersive_mode_confirmations confirmed
adb logcat -c
adb shell am start -W -n "$PKG/.app.MainActivity"

for _ in $(seq 1 90); do
  if adb logcat -d -s SnowyHitch:I | grep -q "首帧已绘制"; then break; fi
  sleep 2
done
adb logcat -d -s SnowyHitch:I
adb logcat -d -s SnowyHitch:I | grep -q "首帧已绘制" || { check "启动"; echo "::error::一直没有画出第一帧"; exit 1; }
sleep 6
check "标题画面"
shot 1-title

# 横屏中间点一下出发，再跳几下
read -r W H < <(adb exec-out screencap -p | python3 -c 'import sys,struct; d=sys.stdin.buffer.read(24); print(*struct.unpack(">II", d[16:24]))')
echo "屏幕 ${W}x${H}"
adb shell input tap $((W / 2)) $((H / 2))
sleep 3
adb shell input tap $((W / 2)) $((H / 2))
sleep 1
shot 2-play
check "滑行"

adb shell input keyevent KEYCODE_BACK
sleep 3
shot 3-pause
check "暂停"
adb shell input keyevent KEYCODE_BACK
sleep 2

# 之后不操作：会撞障碍、被雪崩追上，走完雪崩着色器、墨晕过场和结算画面
for i in 1 2 3 4 5 6; do
  sleep 15
  shot "4-idle-$i"
  check "无人操作 $i"
done

echo "冒烟测试通过"
