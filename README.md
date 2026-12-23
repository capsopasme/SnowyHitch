# 雪地顺风车

单指横屏跑酷打怪：虚空领主在一张方格纸上的雪地里狂奔，成了精的文具一路捣乱。
原生 Java，离线，只用震动权限，需要安卓 13 及以上。原创画面、音乐和音效。

## 玩法

| 手势 | 动作 |
| --- | --- |
| 上滑 | 跳；空中再上滑一次是二段跳 |
| 下滑 | 滑铲；空中下滑是下劈，落地顺势滑出去 |
| 点按 | 爪击，三式连招 |

手指不用抬起，先上后下可以直接接上。三颗心，撞到东西或掉进裂缝各扣一颗。
击败敌人、贴身躲避会攒闪电槽，攒满自动进入 5 秒无敌冲刺。

| 敌人和障碍 | 怎么对付 |
| --- | --- |
| 橡皮墩 | 爪击、踩扁都行 |
| 纸飞机 | 从底下铲过去，或者爪击、踩 |
| 图钉球 | 带刺，不能踩，爪击或跳过 |
| 剪刀蟹 | 要打两下；刀口合上的时候可以踩 |
| 雪人投手 | 爪击能把雪球打回去 |
| 铅笔飞矛 | 先看红色预警线在高处还是低处，铲或跳；看准了也能打断 |
| 挂着的画纸 | 滑铲，或者一爪撕开 |
| 岩石 | 打不动，只能跳 |

| 坐骑 | 特点 |
| --- | --- |
| 大牦牛 | 撞碎一切；下滑震地 |
| 雪团兔 | 三段跳 |
| 老铁锅 | 最快，撞碎一切；点按打旋 |
| 沙燕风筝 | 手指上下拖动控制高低 |

坐骑能替你挡一次伤。完成任务升级，得分倍率提高，还能在任务页换新的魂火颜色。

## 构建

推送到 `main` 后 GitHub Actions 会跑逻辑测试、构建签名 APK，再装到模拟器上启动跑一遍。
`version.txt` 里的版本还没发布过时，测试通过后会自动创建对应的 Release。
其他分支可以在 Actions 页手动运行 *Build APK*，只出 APK，不发版。

签名用仓库 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。

本地构建：`./gradlew assembleRelease`（没设 `KEYSTORE_FILE` 时用调试签名）。

## 目录

- `app/src/main/java/.../game/`：游戏规则和绘制，纯 Java，不依赖安卓
  - `World.java`、`Level.java`、`Entity.java`：规则、关卡生成、敌人
  - `HeroRig.java`：主角骨骼。动作是关节目标，腿用反解踩在地上，换动作时差值平滑归零
  - `Skin.java`、`Cloth.java`：贴图蒙皮与披风布料
  - `Aura.java`、`Shaders.java`：护身死气。粗格子流体模拟，细丝由 AGSL 着色器顺着流速补出来
  - `Scene.java`、`Foes.java`、`Mounts.java`、`Icons.java`：场景、敌人、坐骑、图标的画法
  - `Game.java`：界面、手势识别、打击感
- `app/src/main/java/.../app/`：安卓外壳（画布、触摸、声音、震动、存档）
- `tools/art/`：生成 `assets/art/` 贴图、`ArtTable.java` 和图标。`hero_parts.py` 把 `hero_src/` 里的主角原画拆成零件
- `tools/sim/`：机制测试和机器人试玩，`java Sim 40`
- `tools/preview/`：在电脑上用 Skia 重放绘图指令、渲染截图或试玩录像（同一份着色器）；`HeroLab` 只看主角动作
- `tools/ci/smoke.sh`：模拟器冒烟测试
- `tools/audio/make_audio.py`：合成全部音乐音效
