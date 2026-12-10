import hashlib
from dataclasses import dataclass
from typing import Protocol

import numpy as np
from PIL import Image

from app.settings import settings

# 선택 영역: EXIF 회전을 적용한 사진 기준 (x, y, 너비, 높이) 0~1 비율
Box = tuple[float, float, float, float]


@dataclass
class Detection:
    score: float | None
    mask: np.ndarray                      # (높이, 너비) float32 0~1. 분석하지 않은 곳은 0
    crop_box: tuple[int, int, int, int]   # 모델에 넣은 영역 (left, top, right, bottom) 픽셀
    used_full: bool                       # 사진 전체로 분석했는지


class Detector(Protocol):
    def predict(self, image: np.ndarray, box: Box | None = None) -> Detection:
        """(높이, 너비, 3) uint8 RGB 이미지와 선택 영역을 받아 분석 결과를 돌려준다."""
        ...


class FakeDetector:
    """모델 없이 개발할 때 쓰는 가짜 탐지기. 선택 영역(없으면 사진 전체)의 가운데를 의심한다."""

    def predict(self, image: np.ndarray, box: Box | None = None) -> Detection:
        height, width = image.shape[:2]
        if box is None:
            left, top, right, bottom = 0, 0, width, height
        else:
            x, y, w, h = box
            left, top = round(x * width), round(y * height)
            right, bottom = round((x + w) * width), round((y + h) * height)
        yy, xx = np.ogrid[:height, :width]
        radius = min(right - left, bottom - top) / 4
        distance = np.hypot(yy - (top + bottom) / 2, xx - (left + right) / 2)
        mask = (distance <= radius).astype(np.float32)
        return Detection(0.75, mask, (left, top, right, bottom), box is None)


class PsccDetector:
    """사진 전체를 256x256으로 줄여 분석하는 이전 모델. 선택 영역은 쓰지 않는다."""

    def __init__(self):
        # torch는 무거우니 이 탐지기를 쓸 때만 불러온다
        from food_pscc import FoodEditDetector
        self.model = FoodEditDetector(
            weights=settings.model_weights,
            device=settings.model_device,
            expected_sha256=settings.model_sha256,
        )

    def predict(self, image: np.ndarray, box: Box | None = None) -> Detection:
        height, width = image.shape[:2]
        info, heatmap = self.model.predict(
            Image.fromarray(image), include_debug_score=settings.score_enabled)
        # 표시용 확대: 팀원 infer.py와 같은 bilinear
        mask = np.asarray(
            Image.fromarray(heatmap).resize((width, height), Image.Resampling.BILINEAR),
            dtype=np.float32)
        score = info.get("debug_image_ai_score") if settings.score_enabled else None
        return Detection(score, mask, (0, 0, width, height), True)


class RegionDetector:
    """선택 영역을 정사각형으로 잘라 확대 분석하는 B·6 모델.

    자르는 규칙과 히트맵 복원은 팀원의 pscc_region / roi_geometry를 그대로 쓴다.
    """

    def __init__(self):
        from food_region import pscc_region
        with open(settings.region_weights, "rb") as file:
            digest = hashlib.sha256(file.read()).hexdigest()
        if digest != settings.region_sha256:
            raise RuntimeError(f"가중치 체크섬이 다릅니다: {digest}")
        self.region = pscc_region
        self.model = pscc_region.load_model(settings.region_weights, settings.model_device)

    def predict(self, image: np.ndarray, box: Box | None = None) -> Detection:
        # image는 preprocess.read_image가 EXIF 회전을 적용한 RGB라 pscc_region.open_image와 같다
        result = self.region.analyze(self.model, Image.fromarray(image), box)
        score = result["score"] if settings.score_enabled else None
        return Detection(score, result["heatmap"].astype(np.float32),
                         tuple(int(v) for v in result["crop_box"]), result["used_full"])


def create_detector(name: str) -> Detector:
    if name == "fake":
        return FakeDetector()
    if name == "pscc":
        return PsccDetector()
    if name == "region":
        return RegionDetector()
    raise ValueError(f"알 수 없는 탐지기입니다: {name}")
