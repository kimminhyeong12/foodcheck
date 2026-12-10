"""PSCC-Net 영역 분석 추론 모듈 (FastAPI에서 import해서 사용).

영역 전처리는 평가에 쓴 roi_geometry.py를 그대로 호출한다 (박스 긴 변 2배 정사각형, 최소 64px,
경계에서 안쪽 이동, 안 들어가면 전체 사진, BILINEAR 256, /255). 바꾸면 평가 성능과 달라진다.

사용:
    model = load_model("weights/B6.pt")            # 서버 시작 시 1번
    out = analyze(model, pil_image, box=(x, y, w, h))  # box: EXIF 회전 적용 원본 기준 0~1 비율, None이면 전체 사진
"""
import math
import sys
from pathlib import Path

import numpy as np
import torch
from PIL import Image, ImageOps
from torch.nn import functional as F

sys.path.insert(0, str(Path(__file__).resolve().parent))
import roi_geometry  # 평가에 사용한 영역 전처리·히트맵 복원 코드 (수정 금지)

ROOT = Path(__file__).resolve().parent
NAMES = ("HRNet", "NLCDetection", "DetectionHead")
SIZE = 256
TARGET_FRACTION = 0.5  # 선택 박스 긴 변 / 정사각형 변 (= 정사각형은 긴 변의 2배). 평가와 동일.


def load_model(weight_path, device=None):
    device = device or ("cuda" if torch.cuda.is_available() else "cpu")
    sys.path.insert(0, str(ROOT / "vendor"))
    from models.seg_hrnet import get_seg_model
    from models.seg_hrnet_config import get_hrnet_cfg
    from models.NLCDetection import NLCDetection
    from models.detection_head import DetectionHead
    from utils.config import get_pscc_args

    args = get_pscc_args()
    args.crop_size = [SIZE, SIZE]
    nets = [get_seg_model(get_hrnet_cfg()), NLCDetection(args), DetectionHead(args)]
    ck = torch.load(weight_path, map_location="cpu", weights_only=True)
    states = ck["models"] if "models" in ck else ck
    for name, net in zip(NAMES, nets):
        net.load_state_dict({k.removeprefix("module."): v for k, v in states[name].items()}, strict=True)
        net.to(device).eval()
    return {"nets": nets, "device": device}


def open_image(path_or_file):
    """업로드 파일을 열 때 반드시 이 함수 사용: EXIF 회전을 적용해 브라우저 화면과 같은 방향으로 맞춘다."""
    im = Image.open(path_or_file)
    return ImageOps.exif_transpose(im).convert("RGB")


def square_crop_box(width, height, box_px):
    """평가 코드 roi_geometry.plan_square 그대로 사용. box_px=(x0,y0,x1,y1) 픽셀."""
    g = roi_geometry.plan_square((width, height), box_px)
    return tuple(g["crop_box"]), g["full_frame_fallback"]


@torch.no_grad()
def analyze(model, image, box=None):
    """image: open_image()로 연 PIL RGB. box: (x, y, w, h) 0~1 비율 또는 None.

    반환:
      score        사진 판별 점수(편집 확률 아님, 보정 안 됨 → 사용자에게 숫자로 보여주지 않기로 함)
      crop_box     모델에 넣은 원본 픽셀 영역 (left, top, right, bottom)
      used_full    True면 선택 영역이 커서 전체 사진으로 분석됨 → "확대 분석이 제한됩니다" 안내
      heatmap      원본 크기(H, W) float32 0~1. 크롭 밖은 0. 원본 화면에 그대로 겹치면 됨
    """
    W, H = image.size
    if box is None:
        px = (0, 0, W, H)
    else:
        x, y, w, h = box
        px = (max(0.0, x * W), max(0.0, y * H), min(float(W), (x + w) * W), min(float(H), (y + h) * H))
        if px[2] <= px[0] or px[3] <= px[1]:
            raise ValueError("빈 선택 영역")
    # 평가에 쓴 roi_geometry로 정사각형 크롭 + 256 BILINEAR + /255
    arr, geometry = roi_geometry.prepare_region(image, px)
    nets, dev = model["nets"], model["device"]
    t = torch.from_numpy(arr).unsqueeze(0).to(dev)
    feats = nets[0](t)
    score = float(nets[2](feats).float().softmax(1)[0, 1])
    prob = F.interpolate(nets[1](feats)[0].float(), (SIZE, SIZE), mode="bilinear", align_corners=False)[0, 0].cpu().numpy()
    heat = np.nan_to_num(roi_geometry.restore_heatmap(prob, geometry), nan=0.0)
    return {"score": score, "crop_box": tuple(geometry["crop_box"]), "used_full": bool(geometry["full_frame_fallback"] or box is None),
            "heatmap": heat, "geometry": geometry}


def overlay(image, heatmap, alpha=0.45):
    """확인용 오버레이 PNG (빨강 = 의심)."""
    base = np.asarray(image, np.float32)
    red = np.zeros_like(base); red[..., 0] = 255
    a = (heatmap[..., None] * alpha)
    return Image.fromarray((base * (1 - a) + red * a).clip(0, 255).astype(np.uint8))
