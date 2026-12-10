import base64
import io
import math
from contextlib import asynccontextmanager
from threading import Lock

import numpy as np
from fastapi import FastAPI, Form, HTTPException, UploadFile
from PIL import Image

from app.detector import create_detector
from app.preprocess import read_image
from app.settings import settings

# 모델은 한 번에 한 장씩 처리한다
inference_lock = Lock()
BOX_ERROR = "선택 영역을 다시 지정해주세요."


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.detector = create_detector(settings.detector)
    yield


app = FastAPI(title="Foodcheck inference", lifespan=lifespan)


def parse_box(values):
    """(x, y, 너비, 높이) 0~1 비율. 넷 다 없으면 None(사진 전체)."""
    if all(v is None for v in values):
        return None
    if any(v is None or not math.isfinite(v) for v in values):
        raise HTTPException(400, BOX_ERROR)
    x, y, w, h = values
    if x < 0 or y < 0 or w <= 0 or h <= 0 or x + w > 1.000001 or y + h > 1.000001:
        raise HTTPException(400, BOX_ERROR)
    return x, y, w, h


@app.get("/health")
def health():
    return {"status": "ok", "detector": settings.detector}


@app.post("/predict")
def predict(image: UploadFile,
            boxX: float | None = Form(None), boxY: float | None = Form(None),
            boxW: float | None = Form(None), boxH: float | None = Form(None)):
    box = parse_box((boxX, boxY, boxW, boxH))
    content = image.file.read(settings.max_bytes + 1)
    pixels = read_image(content, settings.max_bytes, settings.max_pixels)
    height, width = pixels.shape[:2]

    try:
        with inference_lock:
            result = app.state.detector.predict(pixels, box)
    except ValueError as exc:
        # 너무 작거나 사진 밖에 있는 영역
        raise HTTPException(400, BOX_ERROR) from exc

    mask = result.mask
    if mask.shape != (height, width) or not np.isfinite(mask).all():
        raise HTTPException(500, "모델 출력이 올바르지 않습니다.")

    gray = (np.clip(mask, 0, 1) * 255).round().astype(np.uint8)
    buffer = io.BytesIO()
    Image.fromarray(gray).save(buffer, format="PNG")
    score = result.score
    return {
        "prediction": None if score is None else ("forged" if score >= 0.5 else "authentic"),
        "forgedScore": None if score is None else float(score),
        "width": width,
        "height": height,
        "heatmapDataUrl": "data:image/png;base64,"
                          + base64.b64encode(buffer.getvalue()).decode(),
        # 실제로 모델에 넣은 영역 (left, top, right, bottom) 픽셀, 사진 전체로 분석했는지
        "cropBox": list(result.crop_box),
        "usedFull": result.used_full,
    }
