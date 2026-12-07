# 逗罗大陆：神王之路 (Douluo: Path of the God King)

一款基于 **Kotlin + Jetpack Compose** 构建的纯单机离线 Android 肉鸽（Roguelike）玄幻 RPG 游戏，主打**锯齿符文魂环 3D 环绕渲染**、**高帧率原生粒子战斗特效**与 **44.1kHz 多声部魂环/玄幻音频合成引擎**。

---

## 核心特性

- **10 大属性武魂 & 进化形态**：涵盖草、土、火、冰、雷、风、金、毒、光、暗十大属性与器/兽/植形态，支持觉醒进化与双生武魂切换。
- **纯净高对比锯齿符文魂环系统**：
  - 6 阶魂环体系：十年白环、百年黄环、千年紫环、万年墨黑环、十万年红环、百万年灿金神环。
  - 纯水平旋转、零杂乱光效，前后景分层（`BACK_HALF` / `FRONT_HALF`）环绕角色下半身至腰际。
- **60–120 FPS 零分配粒子引擎**：基于对象池复用的元素爆发、闪电链、剑气斩击、冲击波与「大须弥炸环」碎裂特效。
- **44.1kHz 多声部程序化音频系统**：
  - 零外部音频资源依赖，纯 PCM 实时合成，支持独立开关古风五声背景音乐（BGM）与全局静音。
  - 6 阶魂环均拥有独立共鸣音色，10 大属性魂技各有专属施法音效，全面覆盖普攻、暴击、炸环、护盾格挡、闪避、疗伤、锻造、黑市交易与神王登基。
- **肉鸽地牢与四大神考**：5 大主线阶梯副本 + 分支地牢节点（魂兽/精英/Boss/奇遇/篝火/黑市）+ 四大神考九关试炼 + 轮回神格永久天赋。
- **纯单机自动存档 & JSON 存档码**：内置 `SharedPreferences` 自动存档，支持一键导出/导入 Base64 存档码备份进度。

---

## 项目目录结构（便于后续扩展优化）

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # 应用入口、Edge-to-Edge 与页面路由分发
├── audio/
│   └── ChiptuneAudioEngine.kt           # 44.1kHz 多声部合成器、6阶魂环专属音效、10属性音效与古风BGM
├── data/
│   ├── GameData.kt                      # 武魂、副本阶段、魂兽模板、魂骨、奇遇事件、黑市与神考数值配置
│   └── SaveStorage.kt                   # 本地自动存档与 JSON Base64 存档码导入导出
├── engine/
│   └── CombatEngine.kt                  # 属性派生计算、元素共鸣/排斥、伤害公式与越级吸环成功率判定
├── model/
│   └── GameModels.kt                    # 玩家、魂环、魂技、魂骨、地牢节点、战斗状态等核心数据模型
├── viewmodel/
│   └── GameViewModel.kt                 # 单向数据流 UiState 与核心游戏循环、音效/特效事件派发
└── ui/
    ├── theme/                           # 暮蓝琉璃与香槟金配色方案 (Color.kt / Theme.kt / Type.kt)
    ├── components/
    │   └── PixelComponents.kt           # 统一玄幻琉璃卡片、动画血蓝条、按钮、音频控制与存档弹窗
    ├── vfx/
    │   ├── SerratedGearSpiritRings.kt   # 锯齿符文魂环渲染器与人物3D环绕展示画布
    │   ├── HighFpsParticleEngine.kt     # 零分配高帧率粒子、闪电、斩击与炸环碎片渲染引擎
    │   ├── PixelBattleStage.kt          # 高帧率战斗舞台（前景/角色/后景分层渲染）
    │   └── PixelSprites.kt              # 24x24 多色阶角色、武魂虚影与魂兽像素精灵绘制
    └── screens/
        ├── TitleAndAwakeningScreens.kt  # 标题展示台、武魂觉醒殿、轮回神殿界面
        ├── DungeonHubScreen.kt          # 地牢分支地图、魂环殿、魂骨与共鸣图鉴界面
        ├── CombatScreen.kt              # 回合制战斗 HUD、魂技牌组与底部操作栏
        └── EncounterAndEndScreens.kt    # 猎魂凝环吸收、奇遇、篝火、黑市、神考与结算界面
```

---

## 本地开发与构建

### 环境要求
- **Android Studio** Ladybug (2024.2+) 或更新版本
- **JDK 17**（编译目标兼容 Java 11）
- **Android SDK**：`compileSdk 36`，`minSdk 24`，`targetSdk 36`

### 常用构建命令

```bash
# 编译 Debug APK
./gradlew :app:assembleDebug

# 运行本地单元测试
./gradlew :app:testDebugUnitTest
```

> 提示：项目为纯单机应用，无需配置 Firebase 或外部 API 密钥即可直接编译运行。

---

## 后续优化建议入口

- **数值与内容扩展**：修改 `data/GameData.kt` 即可新增武魂、魂兽、奇遇事件或调整各阶段数值曲线。
- **魂环与粒子特效迭代**：集中位于 `ui/vfx/SerratedGearSpiritRings.kt` 与 `HighFpsParticleEngine.kt`。
- **音效与配乐调优**：集中位于 `audio/ChiptuneAudioEngine.kt`（可随时调整各阶魂环 FM 谐波、回声混响或新增战斗 BGM 旋律）。
- **界面与动效升级**：全局主题与组件位于 `ui/theme/` 与 `ui/components/PixelComponents.kt`。
