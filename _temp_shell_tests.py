#!/usr/bin/env python3
# 把 shell 测试迁到与源码一致的子包，并补全跨包 import（全程 UTF-8）
import sys, re, pathlib

TB = pathlib.Path("app/src/test/java/com/nongyu/appplus/shell")
ROOT = "com.nongyu.appplus.shell"

# 测试文件 → (新子包, 需要的 import)
PLAN = {
    "ShellStateTest.kt": ("model", [
        "model.BarMode", "model.DismissTarget", "model.OrbMode",
        "model.deriveBarMode", "model.dismissTargetOf",
    ]),
    "BarHeightTest.kt": ("geometry", [
        "model.BarMode", "model.DetailStage",
        "geometry.BarMetrics", "geometry.DetailSnap",
        "geometry.barTargetHeight", "geometry.snapDetailStage",
    ]),
    "CardIntentTest.kt": ("intent", [
        "intent.OpenCard", "intent.ClickIntent", "intent.resolveCourseClick",
        "intent.resolveBlankSlotClick", "intent.currentOpenCard",
    ]),
    "BarMorphStateTest.kt": ("state", [
        "model.BarMode", "model.DetailStage",
        "geometry.BarMetrics", "geometry.barTargetHeight", "geometry.snapDetailStage",
        "state.BarMorphState", "state.rememberBarMorphState",
    ]),
}

for name, (sub, wants) in PLAN.items():
    src = TB / name
    t = src.read_text(encoding="utf-8")
    t = re.sub(r"^package com\.nongyu\.appplus\.shell\s*$",
               f"package {ROOT}.{sub}", t, count=1, flags=re.M)

    dest = TB / sub / name
    dest.parent.mkdir(parents=True, exist_ok=True)

    lines = t.split("\n")
    have = {m.group(1) for m in
            (re.match(r"import ([\w.]+)\s*$", l) for l in lines if l.startswith("import ")) if m}
    add = [f"import {ROOT}.{w}" for w in wants if f"{ROOT}.{w}" not in have]

    if add:
        idxs = [i for i, l in enumerate(lines) if l.startswith("import ")]
        at = idxs[-1] + 1 if idxs else next(i for i, l in enumerate(lines) if l.startswith("package ")) + 2
        lines[at:at] = sorted(add)

    dest.write_text("\n".join(lines), encoding="utf-8")
    src.unlink()
    print(f"{name} -> {sub}/  (+{len(add)} imports)")

# 编码自检
for p in TB.rglob("*.kt"):
    p.read_text(encoding="utf-8")
print("utf-8 ok")
