"""
带固定种子（Seed）的伪随机数工具。

禁止在场景代码中直接使用无种子的 random.* / Math.random()，
保证每次构建或刷新得到的几何形态、旋转角度和道具分布完全一致。
"""
import math


class SeededRng:
    """Mulberry32 确定性 PRNG（跨平台结果与 JS/Three.js 版完全一致）。"""

    def __init__(self, seed: int = 20261222):
        self.initial_seed = seed & 0xFFFFFFFF
        self._state = self.initial_seed

    def next_float(self) -> float:
        """返回 [0.0, 1.0) 均匀分布浮点数。"""
        self._state = (self._state + 0x6D2B79F5) & 0xFFFFFFFF
        t = self._state
        t = ((t ^ (t >> 15)) * (t | 1)) & 0xFFFFFFFF
        t ^= (t + (((t ^ (t >> 7)) * (t | 61)) & 0xFFFFFFFF)) & 0xFFFFFFFF
        return ((t ^ (t >> 14)) & 0xFFFFFFFF) / 4294967296.0

    def range(self, low: float, high: float) -> float:
        return low + (high - low) * self.next_float()

    def int_range(self, low: int, high: int) -> int:
        """返回 [low, high] 闭区间整数。"""
        return low + int(math.floor(self.next_float() * (high - low + 1)))

    def sign(self) -> float:
        return -1.0 if self.next_float() < 0.5 else 1.0

    def choice(self, items):
        if not items:
            raise ValueError("choice() requires a non-empty sequence")
        idx = int(math.floor(self.next_float() * len(items)))
        return items[idx]

    def fork(self, salt: int) -> "SeededRng":
        """按子模块派生独立种子流，避免修改某个模块影响其他模块的随机序列。"""
        mixed = (self.initial_seed ^ ((salt * 0x9E3779B1) & 0xFFFFFFFF)) & 0xFFFFFFFF
        return SeededRng(mixed)
