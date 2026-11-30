#!/usr/bin/env python3
# 一次性：把 shell 包的 package 声明与跨包引用改到位
import sys, re, pathlib

BASE = pathlib.Path("app/src/main/java/com/nongyu/appplus/shell")
ROOT = "com.nongyu.appplus.shell"

# 文件 → 新子包
MOVED = {
    "model":    ["ShellState.kt"],
    "geometry": ["BarHeight.kt"],
    "intent":   ["CardIntent.kt"],
    "state":    ["BarMorphState.kt", "SettingsPanelState.kt",
                 "ScheduleFormState.kt", "CourseDetailState.kt"],
    "overlay":  ["RulerState.kt"],
}

# 每个符号原来在 shell 根包，现在挪到哪个子包
SYMBOLS = {
    # model/ShellState.kt
    "OrbMode": "model", "BarMode": "model", "DetailStage": "model",
    "DismissTarget": "model", "deriveBarMode": "model", "dismissTargetOf": "model",
    # geometry/BarHeight.kt
    "BarMetrics": "geometry", "DetailSnap": "geometry",
    "barTargetHeight": "geometry", "snapDetailStage": "geometry",
    # intent/CardIntent.kt
    "OpenCard": "intent", "ClickIntent": "intent", "resolveCourseClick": "intent",
    "resolveBlankSlotClick": "intent", "currentOpenCard": "intent",
    # state/*
    "BarMorphState": "state", "rememberBarMorphState": "state",
    "SettingsPanelState": "state", "rememberSettingsPanelState": "state",
    "ScheduleFormState": "state", "rememberScheduleFormState": "state",
    "CourseDetailState": "state", "rememberCourseDetailState": "state",
    # overlay/*
    "RulerState": "overlay", "rememberRulerState": "overlay",
    # 未搬运：留在根包
    "MainShell": None, "OrbShellState": None, "rememberOrbShellState": None,
}

# 1) 改被搬文件自己的 package 行
for sub, files in MOVED.items():
    for f in files:
        p = BASE / sub / f
        t = p.read_text(encoding="utf-8")
        t2 = re.sub(r"^package com\.nongyu\.appplus\.shell\s*$",
                    f"package {ROOT}.{sub}", t, count=1, flags=re.M)
        if t == t2:
            print(f"WARN: package 未改 {p}")
        p.write_text(t2, encoding="utf-8")
        print(f"pkg  {sub}/{f}")

# 2) 全仓扫描：把对 shell 根包符号的引用改成新包
WORK = pathlib.Path("app/src")
pat = re.compile(r"^import com\.nongyu\.appplus\.shell\.(\w+)\s*$", re.M)
changed = []
for p in list(WORK.rglob("*.kt")):
    if not p.is_file():
        continue
    t = p.read_text(encoding="utf-8")
    orig = t

    # 2a) 已有 import 逐个重定向
    def fix(m):
        sym = m.group(1)
        sub = SYMBOLS.get(sym, "MISSING")
        if sub == "MISSING":
            return m.group(0)
        if sub is None:
            return m.group(0)          # 仍在根包
        return f"import {ROOT}.{sub}.{sym}"

    t = pat.sub(fix, t)

    # 2b) 同一个包内不再需要 import（文件被搬进同包后）
    m = re.search(r"^package (\S+)\s*$", t, re.M)
    if m:
        own = m.group(1)
        t = re.sub(rf"^import {re.escape(own)}\.\w+\s*$\n", "", t, flags=re.M)

    if t != orig:
        p.write_text(t, encoding="utf-8")
        changed.append(str(p))

print("\n--- 引用重定向 ---")
for c in changed:
    print(" ", c)
print(f"共 {len(changed)} 个文件")
