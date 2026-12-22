"""
农屿浮岛主场景声明式装配入口（完整版）。

运行方式（在仓库根目录）：
    python prototype/island_scene/build.py

输出：
    app/src/main/assets/island/island.glb

架构亮点：
- 声明式 `SCENE_LAYOUT` 数组统一管理所有地面物体的 type / position / rotation / scale / seed / sink；
- 所有草地物体默认微沉 0.04（区间 -0.03~-0.05），确保稳稳扎进草皮形成自然接触暗边；
- 层级结构把主岛及岛上全部内容装入 `IslandAssembly`（供主岛整体呼吸式上下浮动），
  `FloatingRock_01..03` 与 `Cloud_01..04` 独立作为可异相漂移动画的节点暴露给 Filament。
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Any

SCENE_DIR = Path(__file__).resolve().parent
REPO_ROOT = SCENE_DIR.parent.parent
OUT_GLB = REPO_ROOT / "app" / "src" / "main" / "assets" / "island" / "island.glb"

if str(SCENE_DIR) not in sys.path:
    sys.path.insert(0, str(SCENE_DIR))

from modules import (  # noqa: E402
    create_atmosphere_backdrop,
    create_bamboo_fence,
    create_banyan_tree,
    create_chuanxi_house,
    create_farm,
    create_ginkgo_leaf_patch,
    create_ginkgo_tree,
    create_island_base,
    create_sichuan_pavilion,
    create_stepping_stone,
    create_stone_bridge,
    create_water_system,
    create_windmill,
)
from modules.props import create_grass_tuft  # noqa: E402
from palette import PALETTE  # noqa: E402
from rng import SeededRng  # noqa: E402
from scene_core import NodeGroup, export_glb  # noqa: E402
from terrain import (  # noqa: E402
    DEFAULT_STREAM_PATH,
    sample_mesh_ground_y,
    sample_stream_point,
    sample_stream_tangent,
)

DEFAULT_SEED = 20261222
DEFAULT_GROUND_SINK = 0.04  # 统一防浮空微沉（-0.03 ~ -0.05）

# 声明式布局表：每个独立物体的 type / position(x,z) / rotation / scale / seed / sink
SCENE_LAYOUT: list[dict[str, Any]] = [
    # --- 核心建筑群 ---
    {"name": "Windmill", "type": "windmill", "pos": (-2.55, 0.55), "rot": 0.0, "scale": 0.58, "seed": 2001, "sink": 0.04},
    {"name": "ChuanxiHouse_Main", "type": "chuanxi_house", "pos": (0.55, -0.35), "rot": -0.22, "scale": 0.62, "seed": 2002, "sink": 0.04},
    {"name": "ChuanxiHouse_West", "type": "chuanxi_house", "pos": (-1.15, 0.15), "rot": 0.35, "scale": 0.45, "seed": 2003, "sink": 0.04},
    {"name": "ChuanxiHouse_East", "type": "chuanxi_house", "pos": (2.05, -0.85), "rot": -0.58, "scale": 0.41, "seed": 2004, "sink": 0.05},
    {"name": "SichuanPavilion", "type": "sichuan_pavilion", "pos": (-1.25, -2.05), "rot": 0.18, "scale": 0.62, "seed": 2005, "sink": 0.04},

    # --- 双地块微缩农田 ---
    {"name": "Farm_West", "type": "farm", "pos": (-0.95, 1.78), "rot": 0.0, "scale": (0.58, 0.78, 0.58), "seed": 3001, "variant": 0, "sink": 0.035},
    {"name": "Farm_East", "type": "farm", "pos": (0.35, 1.92), "rot": -0.10, "scale": (0.52, 0.78, 0.52), "seed": 3002, "variant": 1, "sink": 0.035},

    # --- 银杏林（东侧暖金宝塔群） ---
    {"name": "Ginkgo_01", "type": "ginkgo", "pos": (2.15, 0.95), "rot": 0.4, "scale": 0.78, "seed": 4001, "variant": 0, "sink": 0.05},
    {"name": "Ginkgo_02", "type": "ginkgo", "pos": (2.95, 0.35), "rot": 1.7, "scale": 0.86, "seed": 4002, "variant": 1, "sink": 0.05},
    {"name": "Ginkgo_03", "type": "ginkgo", "pos": (2.55, 1.65), "rot": 2.9, "scale": 0.68, "seed": 4003, "variant": 2, "sink": 0.05},
    {"name": "Ginkgo_04", "type": "ginkgo", "pos": (1.75, 1.95), "rot": 0.9, "scale": 0.62, "seed": 4004, "variant": 0, "sink": 0.05},
    {"name": "Ginkgo_05", "type": "ginkgo", "pos": (3.35, -0.45), "rot": 4.1, "scale": 0.72, "seed": 4005, "variant": 1, "sink": 0.05},

    # --- 高山榕（后山与西坡常绿华盖背景） ---
    {"name": "Banyan_01", "type": "banyan", "pos": (-2.95, -1.05), "rot": 0.5, "scale": 0.72, "seed": 4101, "variant": 0, "sink": 0.05},
    {"name": "Banyan_02", "type": "banyan", "pos": (1.65, -2.35), "rot": 2.1, "scale": 0.66, "seed": 4102, "variant": 1, "sink": 0.05},
    {"name": "Banyan_03", "type": "banyan", "pos": (0.35, -2.85), "rot": 3.4, "scale": 0.62, "seed": 4103, "variant": 0, "sink": 0.05},
    {"name": "Banyan_04", "type": "banyan", "pos": (-2.55, -2.15), "rot": 4.8, "scale": 0.64, "seed": 4104, "variant": 1, "sink": 0.05},
    {"name": "Banyan_05", "type": "banyan", "pos": (-3.45, 0.15), "rot": 1.2, "scale": 0.58, "seed": 4105, "variant": 0, "sink": 0.05},

    # --- 青石踏脚石小径 ---
    {"name": "SteppingStone_01", "type": "stepping_stone", "pos": (0.20, 0.42), "rot": 0.2, "scale": 0.95, "seed": 5001, "variant": 0, "sink": 0.03},
    {"name": "SteppingStone_02", "type": "stepping_stone", "pos": (-0.08, 0.78), "rot": 1.1, "scale": 0.85, "seed": 5002, "variant": 1, "sink": 0.03},
    {"name": "SteppingStone_03", "type": "stepping_stone", "pos": (-0.32, 1.15), "rot": 2.3, "scale": 0.92, "seed": 5003, "variant": 2, "sink": 0.03},
    {"name": "SteppingStone_04", "type": "stepping_stone", "pos": (-0.18, 1.52), "rot": 0.7, "scale": 0.80, "seed": 5004, "variant": 0, "sink": 0.03},
    {"name": "SteppingStone_05", "type": "stepping_stone", "pos": (0.55, 0.88), "rot": 3.0, "scale": 0.78, "seed": 5005, "variant": 1, "sink": 0.03},
    {"name": "SteppingStone_06", "type": "stepping_stone", "pos": (1.05, 1.10), "rot": 1.6, "scale": 0.88, "seed": 5006, "variant": 2, "sink": 0.03},
    {"name": "SteppingStone_07", "type": "stepping_stone", "pos": (-1.05, 0.92), "rot": 2.8, "scale": 0.86, "seed": 5007, "variant": 0, "sink": 0.03},

    # --- 低矮竹篱笆 ---
    {"name": "BambooFence_01", "type": "bamboo_fence", "pos": (-1.05, 2.52), "rot": 0.05, "scale": 0.96, "seed": 5101, "sink": 0.035},
    {"name": "BambooFence_02", "type": "bamboo_fence", "pos": (0.28, 2.60), "rot": -0.14, "scale": 0.92, "seed": 5102, "sink": 0.035},
    {"name": "BambooFence_03", "type": "bamboo_fence", "pos": (-1.72, 1.98), "rot": 1.48, "scale": 0.86, "seed": 5103, "sink": 0.035},
    {"name": "BambooFence_04", "type": "bamboo_fence", "pos": (1.08, 1.66), "rot": 1.32, "scale": 0.84, "seed": 5104, "sink": 0.035},

    # --- 银杏落叶斑块 ---
    {"name": "GinkgoLeaves_01", "type": "ginkgo_leaves", "pos": (2.15, 1.05), "rot": 0.3, "scale": 1.15, "seed": 5201, "variant": 0, "sink": 0.0},
    {"name": "GinkgoLeaves_02", "type": "ginkgo_leaves", "pos": (2.85, 0.45), "rot": 1.5, "scale": 1.08, "seed": 5202, "variant": 1, "sink": 0.0},
    {"name": "GinkgoLeaves_03", "type": "ginkgo_leaves", "pos": (2.45, 1.72), "rot": 2.4, "scale": 1.02, "seed": 5203, "variant": 2, "sink": 0.0},
    {"name": "GinkgoLeaves_04", "type": "ginkgo_leaves", "pos": (1.78, 1.98), "rot": 0.9, "scale": 0.92, "seed": 5204, "variant": 0, "sink": 0.0},
    {"name": "GinkgoLeaves_05", "type": "ginkgo_leaves", "pos": (3.25, -0.35), "rot": 3.7, "scale": 0.96, "seed": 5205, "variant": 1, "sink": 0.0},
    {"name": "GinkgoLeaves_06", "type": "ginkgo_leaves", "pos": (2.65, 1.18), "rot": 5.1, "scale": 0.88, "seed": 5206, "variant": 2, "sink": 0.0},
    {"name": "GinkgoLeaves_07", "type": "ginkgo_leaves", "pos": (1.42, 1.48), "rot": 1.8, "scale": 0.78, "seed": 5207, "variant": 0, "sink": 0.0},
    {"name": "GinkgoLeaves_08", "type": "ginkgo_leaves", "pos": (0.95, 1.15), "rot": 4.2, "scale": 0.72, "seed": 5208, "variant": 1, "sink": 0.0},
    {"name": "GinkgoLeaves_09", "type": "ginkgo_leaves", "pos": (1.85, 2.55), "rot": 0.6, "scale": 0.76, "seed": 5209, "variant": 2, "sink": 0.0},

    # --- 地面低模小草丛 ---
    {"name": "GrassTuft_01", "type": "grass_tuft", "pos": (3.45, 1.45), "rot": 0.4, "scale": 1.05, "seed": 5301, "variant": 0, "sink": 0.03},
    {"name": "GrassTuft_02", "type": "grass_tuft", "pos": (3.75, 0.82), "rot": 1.2, "scale": 0.90, "seed": 5302, "variant": 1, "sink": 0.03},
    {"name": "GrassTuft_03", "type": "grass_tuft", "pos": (3.15, 2.15), "rot": 2.1, "scale": 1.00, "seed": 5303, "variant": 2, "sink": 0.03},
    {"name": "GrassTuft_04", "type": "grass_tuft", "pos": (1.45, 2.75), "rot": 3.0, "scale": 0.95, "seed": 5304, "variant": 0, "sink": 0.03},
    {"name": "GrassTuft_05", "type": "grass_tuft", "pos": (0.55, 3.05), "rot": 0.8, "scale": 1.10, "seed": 5305, "variant": 1, "sink": 0.03},
    {"name": "GrassTuft_06", "type": "grass_tuft", "pos": (-0.35, 3.10), "rot": 1.9, "scale": 0.92, "seed": 5306, "variant": 2, "sink": 0.03},
    {"name": "GrassTuft_07", "type": "grass_tuft", "pos": (-3.35, 1.35), "rot": 2.7, "scale": 1.05, "seed": 5307, "variant": 0, "sink": 0.03},
    {"name": "GrassTuft_08", "type": "grass_tuft", "pos": (-3.75, 0.55), "rot": 3.9, "scale": 0.95, "seed": 5308, "variant": 1, "sink": 0.03},
    {"name": "GrassTuft_09", "type": "grass_tuft", "pos": (-3.45, -0.45), "rot": 4.4, "scale": 0.88, "seed": 5309, "variant": 2, "sink": 0.03},
    {"name": "GrassTuft_10", "type": "grass_tuft", "pos": (-2.25, 0.05), "rot": 0.3, "scale": 0.82, "seed": 5310, "variant": 0, "sink": 0.03},
    {"name": "GrassTuft_11", "type": "grass_tuft", "pos": (-1.45, 2.85), "rot": 1.5, "scale": 0.90, "seed": 5311, "variant": 1, "sink": 0.03},
    {"name": "GrassTuft_12", "type": "grass_tuft", "pos": (0.85, -1.65), "rot": 2.6, "scale": 1.02, "seed": 5312, "variant": 2, "sink": 0.03},
    {"name": "GrassTuft_13", "type": "grass_tuft", "pos": (2.45, -1.85), "rot": 3.5, "scale": 0.92, "seed": 5313, "variant": 0, "sink": 0.03},
    {"name": "GrassTuft_14", "type": "grass_tuft", "pos": (-2.75, -1.75), "rot": 4.9, "scale": 0.96, "seed": 5314, "variant": 1, "sink": 0.03},
    {"name": "GrassTuft_15", "type": "grass_tuft", "pos": (3.05, -1.35), "rot": 5.4, "scale": 0.86, "seed": 5315, "variant": 2, "sink": 0.03},
    {"name": "GrassTuft_16", "type": "grass_tuft", "pos": (-0.65, -3.15), "rot": 1.1, "scale": 0.98, "seed": 5316, "variant": 0, "sink": 0.03},
    {"name": "GrassTuft_17", "type": "grass_tuft", "pos": (1.15, -2.95), "rot": 2.3, "scale": 0.92, "seed": 5317, "variant": 1, "sink": 0.03},
    {"name": "GrassTuft_18", "type": "grass_tuft", "pos": (3.85, -0.15), "rot": 3.1, "scale": 0.85, "seed": 5318, "variant": 2, "sink": 0.03},
]


def _instantiate_entry(entry: dict[str, Any]) -> NodeGroup:
    kind = entry["type"]
    name = entry["name"]
    seed = entry.get("seed", DEFAULT_SEED)
    variant = entry.get("variant", 0)
    raw_scale = entry.get("scale", 1.0)
    sc = raw_scale if isinstance(raw_scale, tuple) else (raw_scale, raw_scale, raw_scale)

    if kind == "windmill":
        node = create_windmill(SeededRng(seed), PALETTE)
    elif kind == "chuanxi_house":
        node = create_chuanxi_house(SeededRng(seed), PALETTE)
    elif kind == "sichuan_pavilion":
        node = create_sichuan_pavilion(SeededRng(seed), PALETTE)
    elif kind == "farm":
        node = create_farm(SeededRng(seed), PALETTE, crop_variant=variant)
    elif kind == "ginkgo":
        node = create_ginkgo_tree(name, PALETTE, scale=1.0, seed=seed, color_variant=variant)
    elif kind == "banyan":
        node = create_banyan_tree(name, PALETTE, scale=1.0, seed=seed, color_variant=variant)
    elif kind == "stepping_stone":
        node = create_stepping_stone(name, PALETTE, scale=1.0, seed=seed, color_variant=variant)
    elif kind == "bamboo_fence":
        node = create_bamboo_fence(name, PALETTE, scale=1.0, seed=seed, color_variant=variant)
    elif kind == "ginkgo_leaves":
        node = create_ginkgo_leaf_patch(name, PALETTE, scale=1.0, seed=seed, color_variant=variant)
    elif kind == "grass_tuft":
        node = create_grass_tuft(name, PALETTE, scale=1.0, seed=seed, color_variant=variant)
    else:
        raise ValueError(f"Unknown SCENE_LAYOUT type: {kind}")

    node.name = name
    node.scale = sc
    return node


def build_island_scene(seed: int = DEFAULT_SEED) -> NodeGroup:
    """按声明式布局表组装完整川西低模浮岛场景。"""
    rng = SeededRng(seed)
    root = NodeGroup(name="IslandSceneRoot")

    # 主岛总容器：供 Filament 驱动整岛呼吸式轻微上下浮动（与云朵分离）
    island_assembly = NodeGroup(name="IslandAssembly")
    root.add(island_assembly)

    # 1. 主岛底座（生成真实三角网并导出 waterOutlet 锚点，附 HangingVines 与 FloatingRock_01..03）
    island_base = create_island_base(rng.fork(1), PALETTE, stream_path=DEFAULT_STREAM_PATH)
    island_assembly.add(island_base)

    # 2. 独立水系模块（溪流 / 渐隐瀑布 / 动态水纹 / 水沫 / 深埋块石驳岸）
    island_assembly.add(create_water_system(rng.fork(12), PALETTE, stream_path=DEFAULT_STREAM_PATH))

    # 3. 横跨浅溪的青石平板小石桥
    bx, bz = sample_stream_point(DEFAULT_STREAM_PATH, 0.56)
    btx, btz = sample_stream_tangent(DEFAULT_STREAM_PATH, 0.56)
    bridge = create_stone_bridge("StoneBridge_01", PALETTE, scale=1.0, seed=rng.int_range(1000, 9999))
    bridge.translation = (bx, max(0.0, sample_mesh_ground_y(bx, bz)) - 0.04, bz)
    bridge.rotation_y = math.atan2(btx, btz)
    island_assembly.add(bridge)

    # 4. 按声明式 SCENE_LAYOUT 批量装配全部独立物体，统一微沉防浮空
    for entry in SCENE_LAYOUT:
        node = _instantiate_entry(entry)
        x, z = entry["pos"]
        sink = entry.get("sink", DEFAULT_GROUND_SINK)
        y = sample_mesh_ground_y(x, z, sink=sink)
        node.translation = (x, y, z)
        node.rotation_y = entry.get("rot", 0.0)
        island_assembly.add(node)

        # 山顶重檐亭正下方配套独立青石挡土墩座（保持 SichuanPavilion 自身局部原点 Y = 0.0 契约不变）
        if entry["type"] == "sichuan_pavilion":
            plinth = NodeGroup(name="PavilionFoundation", translation=(x, y, z), rotation_y=entry.get("rot", 0.0) + 0.785398)
            plinth.mesh.cyl_grounded(color=PALETTE["chuanxi_stone"], r_bot=1.24, r_top=0.94, height=1.08, segs=4, oy=-1.04)
            for idx, (ox, oz, rw, rh) in enumerate([
                (-0.56, 0.48, 0.26, 0.34),
                (0.58, 0.44, 0.24, 0.30),
                (0.08, 0.66, 0.28, 0.26),
            ]):
                plinth.mesh.cyl_grounded(
                    color=PALETTE["chuanxi_stone"],
                    r_bot=rw * 1.15, r_top=rw * 0.72, height=rh, segs=6,
                    ox=ox, oy=-0.28 - idx * 0.04, oz=oz,
                )
            island_assembly.add(plinth)

    # 5. 远景氛围幕布（雾化远景小岛 / 天际飞鸟 / 少量飘落银杏叶，完全独立于主岛；云层已全部改为 2D）
    root.add(create_atmosphere_backdrop(rng.fork(19), PALETTE))

    return root


def main() -> None:
    scene_root = build_island_scene(DEFAULT_SEED)
    stats = export_glb(scene_root, PALETTE, OUT_GLB)
    print(
        f"[island_scene] Exported complete scene to {OUT_GLB} "
        f"(seed={DEFAULT_SEED}, layout_items={len(SCENE_LAYOUT)}, bytes={stats['bytes']}, "
        f"nodes={stats['nodes']}, meshes={stats['meshes']}, materials={stats['materials']})"
    )


if __name__ == "__main__":
    main()
