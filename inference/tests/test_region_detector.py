"""B·6 모델이 팀원 규칙(긴 변 2배 정사각형, 안쪽 이동, 크면 전체)대로 자르는지 실제 가중치로 확인한다."""
import os

import numpy as np
import pytest

torch = pytest.importorskip("torch")
os.environ.setdefault("DETECTOR", "fake")

from app.detector import RegionDetector  # noqa: E402


@pytest.fixture(scope="module")
def detector():
    return RegionDetector()


def photo(width=400, height=400):
    rng = np.random.default_rng(0)
    return rng.integers(0, 255, (height, width, 3), dtype=np.uint8)


def test_square_crop_twice_the_long_side(detector):
    # 100x50 박스 (100,100)-(200,150) → 긴 변 2배인 200 정사각형, 중심 (150,125)
    result = detector.predict(photo(), (0.25, 0.25, 0.25, 0.125))
    assert result.crop_box == (50, 25, 250, 225)
    assert result.used_full is False
    left, top, right, bottom = result.crop_box
    assert result.mask.shape == (400, 400)
    outside = np.ones((400, 400), bool)
    outside[top:bottom, left:right] = False
    assert result.mask[outside].max() == 0


def test_crop_moves_inside_at_edge(detector):
    # 오른쪽 아래 구석 100x100 박스 → 200 정사각형이 사진 밖으로 나가지 않게 안쪽으로 이동
    result = detector.predict(photo(), (0.75, 0.75, 0.25, 0.25))
    assert result.crop_box == (200, 200, 400, 400)


def test_big_box_falls_back_to_whole_photo(detector):
    # 박스 긴 변(400)이 사진 짧은 변(300)보다 길면 사진 전체를 쓴다
    result = detector.predict(photo(300, 400), (0, 0, 1, 1))
    assert result.crop_box == (0, 0, 300, 400)
    assert result.used_full is True
