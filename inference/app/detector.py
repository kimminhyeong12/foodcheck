from typing import Protocol

import numpy as np
from PIL import Image

from app.settings import settings


class Detector(Protocol):
    def predict(self, image: np.ndarray) -> tuple[float | None, np.ndarray]:
        """(높이, 너비, 3) uint8 RGB 이미지를 받아
        (조작 점수 0~1 또는 None, (높이, 너비) float32 반응 맵 0~1)을 반환한다."""
        ...


class FakeDetector:
    """모델 없이 개발할 때 쓰는 가짜 탐지기. 항상 가운데를 의심한다."""

    def predict(self, image: np.ndarray) -> tuple[float | None, np.ndarray]:
        height, width = image.shape[:2]
        y, x = np.ogrid[:height, :width]
        radius = min(height, width) / 4
        distance = np.hypot(y - height / 2, x - width / 2)
        mask = (distance <= radius).astype(np.float32)
        return 0.75, mask


class PsccDetector:
    """팀원이 전달한 PSCC 모델. 256x256 맵을 원본 크기로 늘려 돌려준다."""

    def __init__(self):
        # torch는 무거우니 이 탐지기를 쓸 때만 불러온다
        from food_pscc import FoodEditDetector
        self.model = FoodEditDetector(
            weights=settings.model_weights,
            device=settings.model_device,
            expected_sha256=settings.model_sha256,
        )

    def predict(self, image: np.ndarray) -> tuple[float | None, np.ndarray]:
        height, width = image.shape[:2]
        info, heatmap = self.model.predict(
            Image.fromarray(image), include_debug_score=settings.score_enabled)
        # 표시용 확대: 팀원 infer.py와 같은 bilinear
        mask = np.asarray(
            Image.fromarray(heatmap).resize((width, height), Image.Resampling.BILINEAR),
            dtype=np.float32)
        score = info.get("debug_image_ai_score") if settings.score_enabled else None
        return score, mask


def create_detector(name: str) -> Detector:
    if name == "fake":
        return FakeDetector()
    if name == "pscc":
        return PsccDetector()
    raise ValueError(f"알 수 없는 탐지기입니다: {name}")