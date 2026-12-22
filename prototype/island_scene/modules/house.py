"""农舍模块（House）—— 灰盒占位版本。"""
from palette import MaterialColor
from rng import SeededRng
from scene_core import NodeGroup


def create_house(rng: SeededRng, palette: dict[str, MaterialColor]) -> NodeGroup:
    """
    返回独立的农舍容器，局部原点 (0, 0, 0) 位于屋基底面中心。
    """
    _ = rng
    group = NodeGroup(name="House", enforce_bottom_origin=True)
    # 灰盒占位：主体立方块
    group.mesh.box_grounded(
        color=palette["graybox_house"],
        sx=2.0,
        sy=1.5,
        sz=1.7,
    )
    return group
