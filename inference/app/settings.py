import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    detector: str = os.getenv("DETECTOR", "fake")
    max_bytes: int = int(os.getenv("MAX_BYTES", 15 * 1024 * 1024))
    # 휴대폰 원본 사진(약 1200만 화소)도 받도록 Spring과 같은 4000만 화소로 맞춘다
    max_pixels: int = int(os.getenv("MAX_PIXELS", 40_000_000))
    # PSCC 모델 설정
    model_device: str = os.getenv("MODEL_DEVICE", "cpu")
    model_weights: str = os.getenv("MODEL_WEIGHTS", "weights/food114_B3128.pt")
    model_sha256: str = os.getenv(
        "MODEL_SHA256",
        "251aa0d0f1d7d8e334ea4a1c22560d755df336a063fc672c7c8c971020fdd690")
    # 점수는 기본으로 끈다
    score_enabled: bool = os.getenv("SCORE_ENABLED", "false").lower() == "true"


settings = Settings()