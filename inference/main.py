"""PSCC_NET_DIR points to the official PSCC-Net checkout with its checkpoints."""
import base64
import io
import os
import sys
from contextlib import asynccontextmanager
from pathlib import Path
from threading import Lock

import numpy as np
import torch
from fastapi import FastAPI, HTTPException, UploadFile
from PIL import Image, UnidentifiedImageError
from torch.nn.functional import interpolate

MAX_BYTES = 15 * 1024 * 1024
MAX_PIXELS = 5_000_000
inference_lock = Lock()


def load_models():
    root = Path(os.environ["PSCC_NET_DIR"]).expanduser().resolve()
    sys.path.insert(0, str(root))
    from models.seg_hrnet import HighResolutionNet
    from models.seg_hrnet_config import get_hrnet_cfg
    from models.NLCDetection import NLCDetection
    from models.detection_head import DetectionHead
    from utils.config import get_pscc_args

    device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
    config = get_pscc_args()

    def load(model, name):
        path = root / "checkpoint" / f"{name}_checkpoint" / f"{name}.pth"
        weights = torch.load(path, weights_only=True, map_location="cpu")
        state = weights.get("state_dict", weights)
        model.load_state_dict({k.removeprefix("module."): v for k, v in state.items()})
        return model.to(device).eval()

    return (device, load(HighResolutionNet(get_hrnet_cfg()), "HRNet"),
            load(DetectionHead(config), "DetectionHead"), load(NLCDetection(config), "NLCDetection"))


@asynccontextmanager
async def lifespan(app):
    app.state.models = load_models()
    yield


app = FastAPI(title="Foodcheck inference", lifespan=lifespan)


def read_image(image):
    content = image.file.read(MAX_BYTES + 1)
    if len(content) > MAX_BYTES:
        raise HTTPException(413, "이미지는 15MB 이하여야 합니다.")
    try:
        with Image.open(io.BytesIO(content)) as source:
            if source.format not in {"JPEG", "PNG"} or source.mode not in {"RGB", "RGBA"}:
                raise HTTPException(415, "RGB 또는 RGBA 형식의 JPG/PNG를 사용하세요.")
            if source.width * source.height > MAX_PIXELS:
                raise HTTPException(413, "500만 픽셀 이하의 이미지를 사용하세요.")
            pixels = np.array(source)
    except Image.DecompressionBombError as exc:
        raise HTTPException(413, "이미지가 너무 큽니다.") from exc
    except (UnidentifiedImageError, OSError, ValueError) as exc:
        raise HTTPException(400, "이미지 파일을 읽을 수 없습니다.") from exc
    if pixels.shape[2] == 4:
        alpha = pixels[:, :, 3:].astype(np.float32) / 255
        pixels = (pixels[:, :, :3] * alpha + 255 * (1 - alpha)).astype(np.uint8)
    return torch.from_numpy(pixels.astype(np.float32) / 255).permute(2, 0, 1).unsqueeze(0)


@app.post("/predict")
def predict(image: UploadFile):
    device, backbone, classifier, localizer = app.state.models
    with inference_lock, torch.inference_mode():
        x = read_image(image).to(device)
        height, width = x.shape[-2:]
        features = backbone(x)
        scores = classifier(features).softmax(dim=1)[0]
        mask = interpolate(localizer(features)[0], size=(height, width),
                           mode="bilinear", align_corners=True)[0, 0]
        if not (torch.isfinite(scores).all() and torch.isfinite(mask).all()):
            raise HTTPException(500, "모델 출력에 유효하지 않은 값이 있습니다.")
        gray = mask.clamp(0, 1).mul(255).round().to(torch.uint8).cpu().numpy()
        buffer = io.BytesIO()
        Image.fromarray(gray).save(buffer, format="PNG")
        return {
            "prediction": ("authentic", "forged")[scores.argmax().item()],
            "forgedScore": scores[1].item(), "width": width, "height": height,
            "heatmapDataUrl": "data:image/png;base64," + base64.b64encode(buffer.getvalue()).decode(),
        }
