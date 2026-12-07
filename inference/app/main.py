import base64
import io
from contextlib import asynccontextmanager
from threading import Lock

import numpy as np
from fastapi import FastAPI, HTTPException, UploadFile
from PIL import Image

from app.detector import create_detector
from app.preprocess import read_image
from app.settings import settings

# 모델은 한 번에 한 장씩 처리한다
inference_lock = Lock()


@asynccontextmanager
async def lifespan(app: FastAPI):
    app.state.detector = create_detector(settings.detector)
    yield


app = FastAPI(title="Foodcheck inference", lifespan=lifespan)


@app.get("/health")
def health():
    return {"status": "ok", "detector": settings.detector}


@app.post("/predict")
def predict(image: UploadFile):
    content = image.file.read(settings.max_bytes + 1)
    pixels = read_image(content, settings.max_bytes, settings.max_pixels)
    height, width = pixels.shape[:2]

    with inference_lock:
        score, mask = app.state.detector.predict(pixels)

    if mask.shape != (height, width) or not np.isfinite(mask).all():
        raise HTTPException(500, "모델 출력이 올바르지 않습니다.")

    gray = (np.clip(mask, 0, 1) * 255).round().astype(np.uint8)
    buffer = io.BytesIO()
    Image.fromarray(gray).save(buffer, format="PNG")
    return {
        "prediction": None if score is None else ("forged" if score >= 0.5 else "authentic"),
        "forgedScore": None if score is None else float(score),
        "width": width,
        "height": height,
        "heatmapDataUrl": "data:image/png;base64,"
                          + base64.b64encode(buffer.getvalue()).decode(),
    }