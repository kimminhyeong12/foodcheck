import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    # fake: 모델 없이 개발 / pscc: 사진 전체 분석(이전 모델) / region: 선택 영역 확대 분석(B·6)
    detector: str = os.getenv("DETECTOR", "fake")
    max_bytes: int = int(os.getenv("MAX_BYTES", 15 * 1024 * 1024))
    # 휴대폰 원본 사진(약 1200만 화소)도 받도록 Spring과 같은 4000만 화소로 맞춘다
    max_pixels: int = int(os.getenv("MAX_PIXELS", 40_000_000))
    model_device: str = os.getenv("MODEL_DEVICE", "cpu")
    # 사진 전체 분석 모델 (DETECTOR=pscc)
    model_weights: str = os.getenv("MODEL_WEIGHTS", "weights/food114_B3128.pt")
    model_sha256: str = os.getenv(
        "MODEL_SHA256",
        "251aa0d0f1d7d8e334ea4a1c22560d755df336a063fc672c7c8c971020fdd690")
    # 선택 영역 분석 모델 (DETECTOR=region)
    region_weights: str = os.getenv("REGION_WEIGHTS", "weights/B6.pt")
    region_sha256: str = os.getenv(
        "REGION_SHA256",
        "5d0aa5283cc3ebef7232afdd2d160c8757b6f3f14a9b9d2e74feee1617a45cf9")
    # 점수는 기본으로 끈다
    score_enabled: bool = os.getenv("SCORE_ENABLED", "false").lower() == "true"


settings = Settings()
