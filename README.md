# 逗罗大陆：神王之路 (Douluo: Path of the God King)

一款基于 **Kotlin + Jetpack Compose** 构建的 Android 肉鸽（Roguelike）玄幻 RPG 游戏，主打**锯齿符文魂环 3D 环绕渲染**、**高帧率原生粒子战斗特效**与 **44.1kHz 多声部魂环/玄幻音频合成引擎**，并支持成神后的「神界征途 · 五重神阶」扩展主线与无尽深渊双榜试炼。

---

## 核心特性

- **10 大属性武魂 & 进化形态**：涵盖草、土、火、冰、雷、风、金、毒、光、暗十大属性与器/兽/植形态，支持觉醒进化与双生武魂切换；第七魂环严格契合当前武魂属性并固定觉醒「武魂真身」（两回合全属性 +50%、同系魂技耗蓝 -15%）。
- **纯净高对比锯齿符文魂环系统**：
  - 6 阶魂环体系：十年白环、百年黄环、千年紫环、万年墨黑环、十万年红环、百万年灿金神环。
  - 锚定人物像素比例的立体纺锤环绕阵列与「一环一卡 · 左右双键合体」十万年双魂技操作栏。
- **60–120 FPS 零分配粒子引擎**：基于对象池复用的元素爆发、闪电链、剑气斩击、冲击波、武魂真身巨大虚影与「大须弥炸环」碎裂特效。
- **44.1kHz 多声部程序化音频系统**：支持独立开关古风五声背景音乐（BGM）与全局静音，6 阶魂环与 10 大属性各有专属音色。
- **主线试炼、成神神界与无尽深渊双榜**：
  - 7 大主线阶梯副本 + 6 位原著剧情宿敌演武切磋 + 四大神考九关试炼；通过九考后自动保留存档并开启**「神界征途 · 五重神阶」**（三级神 → 至高创世神王、8 大神界强敌、6 大神位自由配置与主动神王轮回）。
  - 魂导器与魂骨强化封顶 `+10`，更换高阶装备时按 `+0` 基础战力比对并 **100% 无损继承强化与祝福**。
- **本地存档码与双模式孤立保护**：内置 `SharedPreferences` 自动存档、JSON Base64 存档码导入导出及防降分保护机制。

---

## 项目目录结构

```text
app/src/main/java/com/example/
├── MainActivity.kt                      # 应用入口、Edge-to-Edge、BackHandler 与页面路由分发
├── audio/
│   └── ChiptuneAudioEngine.kt           # 44.1kHz 多声部合成器、6阶魂环专属音效、10属性音效与古风BGM
├── data/
│   ├── GameData.kt                      # 武魂、副本阶段、魂兽模板、神界8大Boss与剧情宿敌配置
│   ├── EndlessEventsCatalog.kt          # 32种无尽深渊专属奇遇事件目录
│   ├── LeaderboardRepository.kt         # 无尽深渊双榜本地缓存与云端防回退同步
│   └── SaveStorage.kt                   # 本地自动存档（主线/无尽严格隔离）与 JSON Base64 存档码
├── engine/
│   ├── CombatEngine.kt                  # 属性派生、元素共鸣/排斥、武魂真身与伤害公式
│   ├── CraftsmanAndGearEngine.kt        # 魂导工坊 +10 强化上限、+0基础战力比对与无损继承引擎
│   └── EndlessAndGodhoodEngine.kt       # 无尽深渊、四大神考、神位领域与百万年升华引擎
├── model/
│   ├── GameModels.kt                    # 玩家、魂环、魂技、魂骨、地牢节点与战斗状态模型
│   └── EndlessAndGodhoodModels.kt       # 五重神阶 DivineRank、6大神位与深渊词缀模型
├── viewmodel/
│   └── GameViewModel.kt                 # 单向数据流 UiState 与核心战斗/神界/深渊逻辑
└── ui/
    ├── theme/                           # 暮蓝琉璃与高对比魂环配色方案
    ├── components/
    │   └── PixelComponents.kt           # 统一玄幻琉璃卡片、紧凑血蓝条、按钮与存档弹窗
    ├── vfx/                             # 锯齿魂环阵列、像素精灵与高帧率粒子舞台
    └── screens/
        ├── TitleAndAwakeningScreens.kt  # 标题展示台、武魂觉醒殿、轮回神殿界面
        ├── DungeonHubScreen.kt          # 地牢分支地图、魂环殿、魂骨、工坊与神界入口
        ├── DivineRealmScreen.kt         # 成神后「神界征途 · 五重神阶」8大强敌与神位配置界面
        ├── CombatScreen.kt              # 紧凑战斗 HUD、「一环一卡」双魂技卡与底部操作栏
        ├── EndlessHubScreen.kt          # 无尽深渊冲层大本营与赐福/词缀界面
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
