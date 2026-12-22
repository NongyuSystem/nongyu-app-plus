"""
全局配色配置对象（PALETTE）。

现阶段占位灰盒测试场景统一使用 graybox_* 中性色；
后续进入细节建模阶段时，只需在此集中调整对应材质色板，无需改动各模块几何逻辑。
"""
from dataclasses import dataclass


@dataclass(frozen=True)
class MaterialColor:
    name: str
    rgba: tuple[float, float, float, float]
    roughness: float = 0.90
    metallic: float = 0.0
    # 可选纵向平滑 Alpha 渐变贴图规格（(fade_start_v, fade_end_v, base_alpha)），
    # 导出为嵌入 GLB 的 1x128 RGBA PNG，用于瀑布单一连续网格丝滑虚化消散。
    alpha_fade: tuple[float, float, float] | None = None
    # 可选线性自发光 RGB（导出为 glTF emissiveFactor，如柔顺云朵背光面淡天蓝提亮）。
    emissive: tuple[float, float, float] | None = None


# 白模审阅开关：True 时所有材质统一映射为中性哑光白模灰阶（仅看体块、比例、密度与光影）；
# 改为 False 即刻恢复全部正式/川西色板。
CLAY_MODE: bool = False


def _to_clay(rgba: tuple[float, float, float, float]) -> tuple[float, float, float, float]:
    """保持明度层次关系，将任意色值投影到干净的暖白-浅灰白模区间。"""
    lum = 0.299 * rgba[0] + 0.587 * rgba[1] + 0.114 * rgba[2]
    # 轻微压缩对比度，避免纯黑或过曝纯白，呈现柔和石膏白模质感
    v = 0.52 + lum * 0.42
    v = min(0.95, max(0.45, v))
    return (v, v, v * 0.985, rgba[3])


def make_low_poly_material(
    name: str,
    rgba: tuple[float, float, float, float],
    roughness: float = 0.90,
) -> MaterialColor:
    """
    统一低模纸艺材质工厂函数（哑光《纪念碑谷》质感规范）：
    - 强制零金属度（metallic = 0.0），消除反光塑料感；
    - 粗糙度钳位在 [0.85, 0.95] 哑光区间；
    - 配合 MeshBuilder 逐三角面独立法线，实现纯正平面着色（Flat Shading）。
    """
    clamped_roughness = min(0.95, max(0.85, float(roughness)))
    final_rgba = _to_clay(rgba) if CLAY_MODE else rgba
    return MaterialColor(
        name=name,
        rgba=final_rgba,
        roughness=clamped_roughness,
        metallic=0.0,
    )


PALETTE: dict[str, MaterialColor] = {
    # --- 灰盒占位测试色板（当前阶段使用，统一走哑光低模材质规范） ---
    "graybox_base": make_low_poly_material("graybox_base", (0.62, 0.65, 0.63, 1.0), roughness=0.93),
    "graybox_base_top": make_low_poly_material("graybox_base_top", (0.56, 0.64, 0.59, 1.0), roughness=0.91),
    "graybox_windmill": make_low_poly_material("graybox_windmill", (0.80, 0.78, 0.74, 1.0), roughness=0.88),
    "graybox_house": make_low_poly_material("graybox_house", (0.74, 0.71, 0.66, 1.0), roughness=0.89),
    "graybox_tree_ginkgo": make_low_poly_material("graybox_tree_ginkgo", (0.72, 0.69, 0.52, 1.0), roughness=0.90),
    "graybox_tree_banyan": make_low_poly_material("graybox_tree_banyan", (0.48, 0.59, 0.51, 1.0), roughness=0.92),
    "graybox_farm": make_low_poly_material("graybox_farm", (0.56, 0.50, 0.43, 1.0), roughness=0.95),
    "graybox_props": make_low_poly_material("graybox_props", (0.60, 0.57, 0.54, 1.0), roughness=0.92),
    "graybox_cloud": make_low_poly_material("graybox_cloud", (0.89, 0.91, 0.93, 1.0), roughness=0.95),

    # --- 预留正式低多边形色板（后续模块细节阶段启用） ---
    "grass_fresh": make_low_poly_material("grass_fresh", (0.42, 0.72, 0.44, 1.0), roughness=0.90),
    "soil_warm": make_low_poly_material("soil_warm", (0.46, 0.30, 0.19, 1.0), roughness=0.95),
    "rock_slate": make_low_poly_material("rock_slate", (0.46, 0.47, 0.48, 1.0), roughness=0.94),
    "ginkgo_gold": make_low_poly_material("ginkgo_gold", (0.93, 0.76, 0.24, 1.0), roughness=0.86),
    "banyan_deep": make_low_poly_material("banyan_deep", (0.20, 0.50, 0.30, 1.0), roughness=0.88),
    "wood_warm": make_low_poly_material("wood_warm", (0.55, 0.36, 0.20, 1.0), roughness=0.90),
    "plaster_cream": make_low_poly_material("plaster_cream", (0.95, 0.92, 0.85, 1.0), roughness=0.87),
    "roof_sage": make_low_poly_material("roof_sage", (0.24, 0.58, 0.44, 1.0), roughness=0.86),
    "roof_coral": make_low_poly_material("roof_coral", (0.86, 0.50, 0.40, 1.0), roughness=0.86),
    "cloud_soft": make_low_poly_material("cloud_soft", (0.96, 0.97, 0.98, 1.0), roughness=0.95),
    # 柔顺云朵专属材质：微冷白 #f8fbff + 浅天蓝自发光 #dceeff * 0.45（线性空间），消除灰水泥感
    "cloud_puff_smooth": MaterialColor(
        name="cloud_puff_smooth",
        rgba=(0.91, 0.96, 1.0, 1.0),
        roughness=0.92,
        metallic=0.0,
        emissive=(0.322, 0.385, 0.450),
    ),

    # --- 远景氛围幕布专属色板（AtmosphereBackdrop，与主岛完全解耦） ---
    "cloud_sea_soft": MaterialColor(
        name="cloud_sea_soft",
        rgba=(0.94, 0.95, 0.97, 1.0),
        roughness=0.95,
        metallic=0.0,
        emissive=(0.34, 0.37, 0.42),
    ),
    "islet_haze_rock": make_low_poly_material("islet_haze_rock", (0.64, 0.72, 0.78, 1.0), roughness=0.95),
    "islet_haze_grass": make_low_poly_material("islet_haze_grass", (0.60, 0.72, 0.74, 1.0), roughness=0.94),
    "sky_bird_dark": make_low_poly_material("sky_bird_dark", (0.28, 0.34, 0.40, 1.0), roughness=0.90),
    "atmosphere_ginkgo_leaf": make_low_poly_material("atmosphere_ginkgo_leaf", (0.94, 0.78, 0.28, 1.0), roughness=0.88),

    # --- 川西冷暖对比专属色板（低饱和哑光纸艺规范） ---
    "chuanxi_wall": make_low_poly_material("chuanxi_wall", (0.91, 0.88, 0.81, 1.0), roughness=0.91),
    "chuanxi_tile": make_low_poly_material("chuanxi_tile", (0.24, 0.29, 0.34, 1.0), roughness=0.89),
    "chuanxi_ridge": make_low_poly_material("chuanxi_ridge", (0.31, 0.36, 0.41, 1.0), roughness=0.87),
    "chuanxi_timber": make_low_poly_material("chuanxi_timber", (0.25, 0.17, 0.12, 1.0), roughness=0.90),
    "chuanxi_pillar": make_low_poly_material("chuanxi_pillar", (0.42, 0.19, 0.15, 1.0), roughness=0.88),
    "chuanxi_stone": make_low_poly_material("chuanxi_stone", (0.40, 0.43, 0.44, 1.0), roughness=0.94),
    "chuanxi_paper": make_low_poly_material("chuanxi_paper", (0.85, 0.78, 0.62, 1.0), roughness=0.92),
    "chuanxi_lantern": make_low_poly_material("chuanxi_lantern", (0.68, 0.23, 0.18, 1.0), roughness=0.86),
    "chuanxi_finial": make_low_poly_material("chuanxi_finial", (0.68, 0.56, 0.34, 1.0), roughness=0.86),

    # --- 树木 / 竹篱 / 山岚云团专属低饱和色板 ---
    "bark_ginkgo": make_low_poly_material("bark_ginkgo", (0.42, 0.36, 0.30, 1.0), roughness=0.93),
    "bark_banyan": make_low_poly_material("bark_banyan", (0.31, 0.26, 0.22, 1.0), roughness=0.94),
    "ginkgo_bright": make_low_poly_material("ginkgo_bright", (0.95, 0.80, 0.26, 1.0), roughness=0.87),
    "ginkgo_amber": make_low_poly_material("ginkgo_amber", (0.85, 0.62, 0.20, 1.0), roughness=0.88),
    "banyan_mid": make_low_poly_material("banyan_mid", (0.24, 0.52, 0.31, 1.0), roughness=0.89),
    "banyan_olive": make_low_poly_material("banyan_olive", (0.42, 0.58, 0.30, 1.0), roughness=0.88),
    "bamboo_pole": make_low_poly_material("bamboo_pole", (0.52, 0.56, 0.34, 1.0), roughness=0.89),
    "bamboo_tie": make_low_poly_material("bamboo_tie", (0.30, 0.24, 0.18, 1.0), roughness=0.92),

    # --- 水系专属色板（单一连续网格平滑 Alpha 渐变贴图 + 实色乳白水纹/水沫） ---
    "water_teal": make_low_poly_material("water_teal", (0.36, 0.68, 0.70, 0.86), roughness=0.86),
    "water_teal_deep": make_low_poly_material("water_teal_deep", (0.28, 0.58, 0.62, 0.88), roughness=0.87),
    "water_continuous": MaterialColor(
        name="water_continuous",
        rgba=(0.33, 0.67, 0.70, 1.0),
        roughness=0.86,
        metallic=0.0,
        alpha_fade=(0.58, 0.96, 0.88),
    ),
    "water_streak_solid": make_low_poly_material("water_streak_solid", (0.95, 0.98, 0.98, 1.0), roughness=0.92),
    "water_foam": make_low_poly_material("water_foam", (0.95, 0.98, 0.98, 1.0), roughness=0.92),

    # --- 农田作物低饱和哑光色板 ---
    "crop_leaf_dark": make_low_poly_material("crop_leaf_dark", (0.28, 0.56, 0.30, 1.0), roughness=0.90),
    "crop_leaf_fresh": make_low_poly_material("crop_leaf_fresh", (0.48, 0.72, 0.36, 1.0), roughness=0.89),
    "windmill_sail": make_low_poly_material("windmill_sail", (0.94, 0.90, 0.80, 1.0), roughness=0.88),
}


def register_palette_variants(
    palette: dict[str, MaterialColor],
    base_key: str,
    deltas: tuple[float, ...],
) -> list[MaterialColor]:
    """
    为指定材质在全局 PALETTE 中注册若干极轻微明度波动变体，
    强化低模相邻切面的块面层次感（仍严格遵循哑光零金属度规范）。
    """
    base = palette[base_key]
    variants: list[MaterialColor] = []
    for idx, d in enumerate(deltas):
        key = f"{base_key}_v{idx}"
        if key not in palette:
            r = min(1.0, max(0.0, base.rgba[0] + d))
            g = min(1.0, max(0.0, base.rgba[1] + d))
            b = min(1.0, max(0.0, base.rgba[2] + d))
            palette[key] = make_low_poly_material(
                key,
                (r, g, b, base.rgba[3]),
                roughness=base.roughness,
            )
        variants.append(palette[key])
    return variants

