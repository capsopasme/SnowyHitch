# 雪地顺风车

单指横屏滑雪跑酷：虚空领主下山，身后是雪崩，一路搭上各种“顺风车”。
玩法属于《滑雪大冒险》一类，坐骑、景物、音乐音效都是原创。水墨远景（AGSL 着色器）配 2D 涂鸦前景，极简扁平界面。
原生 Java，离线，只用震动权限，需要安卓 13 及以上。

## 玩法

- **轻点**：跳跃
- **空中按住**：后空翻；松手后身体会回正，落地前摆正就不会摔
- 翻得稳、落得漂亮会攒“顺风”，攒满进入 5 秒无敌冲刺
- 彩旗索可以滑行，屋顶可以上去滑，裂缝要跳过去
- 地形有断崖、梯田和大飞台，从崖口冲出去有更长的滞空
- 铃铛按跳跃轨迹排列：起跳前随当前速度微调，照着弧线的起点跳就能一串吃下

| 坐骑 | 怎么玩 |
| --- | --- |
| 大牦牛 | 撞碎障碍；空中按住震地，把雪崩震退 |
| 雪团兔 | 空中还能再跳两下，可以翻跟头 |
| 老铁锅 | 跑得快、落地宽容；空中按住打旋 |
| 沙燕风筝 | 按住上升、松手下降，天上有铃铛 |

道具有吸铃磁铁、护身铃和热姜汤。完成任务升级，得分倍率提高，还能解锁新的魂火颜色。

## 构建

推送到 `main` 后 GitHub Actions 会跑逻辑测试、构建签名 APK，再装到模拟器上启动跑一遍。
`version.txt` 里的版本还没发布过时，测试通过后会自动创建对应的 Release。

签名用仓库 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。

本地构建：`./gradlew assembleRelease`（没设 `KEYSTORE_FILE` 时用调试签名）。

## 目录

- `app/src/main/java/.../game/`：游戏规则和绘制，纯 Java，不依赖安卓
  - `Ink.java`、`Assets.java`：远景笔墨在开局时用代码画出，主角和前景贴图从 `assets/art/` 读取
  - `Shaders.java`：天空、雪面、雪崩、墨晕等 AGSL 着色器
  - `Rig.java`、`Camera.java`：角色动作与运镜
- `app/src/main/java/.../app/`：安卓外壳（画布、声音、震动、存档）
- `app/src/main/assets/fonts/`：思源宋体子集（OFL），文字改动后跑 `tools/fonts/subset.py`
- `tools/art/`：生成 `assets/art/` 贴图和 `ArtTable.java`（`doodle.py` 画涂鸦素材，`matte.py` 给主角原图抠像）
- `tools/sim/`：机制测试和机器人试玩，`java Sim 40`
- `tools/preview/`：在电脑上用 Skia 重放绘图指令、渲染截图（同一份着色器）
- `tools/ci/smoke.sh`：模拟器冒烟测试
- `tools/audio/make_audio.py`：合成全部音乐音效
