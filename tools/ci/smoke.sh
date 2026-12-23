#!/usr/bin/env bash
# 模拟器冒烟测试：装上 APK 实际跑一遍。着色器写错、素材解码崩溃这类问题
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

read -r W H < <(adb exec-out screencap -p | python3 -c 'import sys,struct; d=sys.stdin.buffer.read(24); print(*struct.unpack(">II", d[16:24]))')
echo "屏幕 ${W}x${H}"
# 界面按高 720 设计：横向按比例、纵向按 H/720 换算
px() { echo $((W * $1 / 1000)); }
py() { echo $((H * $1 / 720)); }

# 任务页进出一次，再点“开始”
adb shell input tap $(( $(px 695) - H * 123 / 720 )) "$(py 476)"
sleep 3
shot 2-tasks
adb shell input keyevent KEYCODE_BACK
sleep 2
adb shell input tap "$(px 695)" "$(py 352)"
sleep 2
# 手势：上滑跳、再上滑二段跳、下滑、点按斩击
adb shell input swipe "$(px 300)" "$(py 480)" "$(px 300)" "$(py 300)" 90
adb shell input swipe "$(px 300)" "$(py 480)" "$(px 300)" "$(py 300)" 90
shot 3-jump
sleep 1
adb shell input swipe "$(px 300)" "$(py 300)" "$(px 300)" "$(py 480)" 90
shot 4-slide
adb shell input tap "$(px 700)" "$(py 480)"
shot 5-slash
check "奔跑"

adb shell input keyevent KEYCODE_BACK
sleep 3
shot 6-pause
check "暂停"
adb shell input keyevent KEYCODE_BACK
sleep 2

# 之后不操作：会撞上障碍把心掉光，走完死亡和结算画面
for i in 1 2 3 4; do
  sleep 12
  shot "7-idle-$i"
  check "无人操作 $i"
done

echo "冒烟测试通过"
