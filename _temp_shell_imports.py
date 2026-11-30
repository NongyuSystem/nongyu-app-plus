#!/usr/bin/env python3
# 一次性：给搬到子包的文件补上跨包 import（原先靠同包隐式可见）
import sys, re, pathlib

BASE = pathlib.Path("app/src/main/java/com/nongyu/appplus/shell")
ROOT = "com.nongyu.appplus.shell"

# 文件 → 它现在需要的跨子包 import（根包符号 + 其他子包符号）
NEEDS = {
    "model/ShellState.kt": [],
    "geometry/BarHeight.kt": ["model.BarMode", "model.DetailStage"],
    "intent/CardIntent.kt": [],
    "state/BarMorphState.kt": ["model.BarMode", "model.DetailStage",
                               "geometry.BarMetrics", "geometry.DetailSnap",
                               "geometry.barTargetHeight", "geometry.snapDetailStage"],
    "state/SettingsPanelState.kt": [],
    "state/ScheduleFormState.kt": [],
    "state/CourseDetailState.kt": [],
    "overlay/RulerState.kt": [],
    # 留在根包、但引用了子包符号
    "OrbShellState.kt": ["model.BarMode", "model.OrbMode"],
    "MainShell.kt": [
        "model.BarMode", "model.OrbMode", "model.DetailStage", "model.DismissTarget",
        "model.deriveBarMode", "model.dismissTargetOf",
        "geometry.BarMetrics", "geometry.barTargetHeight",
        "intent.ClickIntent", "intent.OpenCard", "intent.currentOpenCard",
        "intent.resolveBlankSlotClick", "intent.resolveCourseClick",
        "state.SettingsPanelState", "state.rememberSettingsPanelState",
        "state.ScheduleFormState", "state.rememberScheduleFormState",
        "state.CourseDetailState", "state.rememberCourseDetailState",
        "state.rememberBarMorphState", "state.BarMorphState",
        "overlay.RulerState", "overlay.rememberRulerState",
    ],
}

# 子包之间互相引用
EXTRA = {
    "bar/DetailCardContent.kt": [],
    "bar/MorphingBottomBar.kt": [],
    "orb/OrbHost.kt": [],
}

for rel, wants in NEEDS.items():
    p = BASE / rel
    t = p.read_text(encoding="utf-8")
    lines = t.split("\n")
    pkg_i = next(i for i, l in enumerate(lines) if l.startswith("package "))

    # 已有 import 集合
    have = set()
    for l in lines:
        m = re.match(r"import ([\w.]+)$", l)
        if m:
            have.add(m.group(1))

    add = []
    for w in wants:
        fq = f"{ROOT}.{w}"
        if fq not in have:
            add.append(f"import {fq}")

    if not add:
        continue

    # 插到最后一个 import 之后；没有 import 就插到 package 下一行（空行之后）
    import_idxs = [i for i, l in enumerate(lines) if l.startswith("import ")]
    if import_idxs:
        at = import_idxs[-1] + 1
        lines[at:at] = sorted(add)
    else:
        at = pkg_i + 1
        lines[at:at] = [""] + sorted(add)

    p.write_text("\n".join(lines), encoding="utf-8")
    print(f"{rel}: +{len(add)} imports")
