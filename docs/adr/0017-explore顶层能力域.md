# ADR-0017 新增 `explore` 顶层能力域承载「探索」广场与雷达瀑布流

- 状态：已采纳（2026-12-10）
- 相关：ADR-0008（顶层包按能力域切分）、`docs/prototypes/explore-radar-prototype.html`、`docs/specs/界面层.md`

## 背景

底栏第 3 个 Tab「探索」（`AppPageId.EXPLORE`）此前仅预留了路由槽位，尚无具体实现。
维护者通过 H5 原型确认了探索页的交互骨架：
点击「探索」后立即异步加载并预排瀑布流（暂不显示）→ 校区地图轮廓淡入 → 从「探索」入口发出雷达波 → 雷达点锚定目标坐标 → 地图放大淡出 → 点变形为等宽不等高的流动式内容卡片（帖子、校园通知、二课活动等）。

## 决策

新增**独立顶层能力域** `explore`（单数具名），按 ADR-0008 严格分层：

```text
explore/
├── model/   ExploreCategory、ExploreCardItem、ExploreFeedState（纯 Kotlin，零 android/compose）
├── logic/   ExploreWaterfallLogic（两列等宽不等高瀑布流排布与坐标计算，纯 JVM 单测）
├── data/    ExploreRepository（并行拉取帖子/公告/二课等真实数据源，不造假数据）
└── ui/      ExploreHome、地图轮廓绘制、雷达波动画、点变卡片与流动瀑布流界面
```

依赖方向 `model ← logic ← data ← ui`，且 `design ← ui`。`model/` 与 `logic/` 禁止 import `android.*` 与 `androidx.compose.*`。
