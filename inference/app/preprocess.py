import io

import numpy as np
from fastapi import HTTPException
from PIL import Image, ImageOps, UnidentifiedImageError


def read_image(content: bytes, max_bytes: int, max_pixels: int) -> np.ndarray:
    """업로드 바이트를 검사하고 (높이, 너비, 3) uint8 RGB 배열로 바꾼다."""
    if len(content) > max_bytes:
        raise HTTPException(413, "이미지 용량이 너무 큽니다.")
    try:
        with Image.open(io.BytesIO(content)) as source:
            if source.format not in {"JPEG", "PNG"}:
                raise HTTPException(415, "JPG 또는 PNG 사진을 사용해주세요.")
            if source.width * source.height > max_pixels:
                raise HTTPException(413, "이미지 해상도가 너무 큽니다.")
            # 휴대폰 사진의 회전 정보를 실제 픽셀에 적용한다
            image = ImageOps.exif_transpose(source)
            pixels = np.array(image.convert("RGB"))
            if image.mode not in {"RGB", "RGBA"}:
                raise HTTPException(415, "RGB 또는 RGBA 형식의 사진을 사용해주세요.")
            pixels = np.array(image)
    except Image.DecompressionBombError as exc:
        raise HTTPException(413, "이미지 해상도가 너무 큽니다.") from exc
    except (UnidentifiedImageError, OSError, ValueError) as exc:
        raise HTTPException(400, "이미지 파일을 읽을 수 없습니다.") from exc

    if pixels.shape[2] == 4:
        # 투명한 부분은 흰 배경으로 합성한다
        alpha = pixels[:, :, 3:].astype(np.float32) / 255
        pixels = (pixels[:, :, :3] * alpha + 255 * (1 - alpha)).astype(np.uint8)
    return pixels