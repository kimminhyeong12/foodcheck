import io

from fastapi.testclient import TestClient
from PIL import Image

from app.main import app


def image_bytes(size=(40, 20), mode="RGB", fmt="PNG"):
    buffer = io.BytesIO()
    Image.new(mode, size).save(buffer, format=fmt)
    return buffer.getvalue()


def test_health():
    with TestClient(app) as client:
        response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"


def test_predict_returns_score_and_heatmap_of_same_size():
    with TestClient(app) as client:
        response = client.post("/predict", files={"image": ("a.png", image_bytes(), "image/png")})
    assert response.status_code == 200
    body = response.json()
    assert body["forgedScore"] == 0.75
    assert (body["width"], body["height"]) == (40, 20)
    assert body["heatmapDataUrl"].startswith("data:image/png;base64,")


def test_rejects_non_image():
    with TestClient(app) as client:
        response = client.post("/predict", files={"image": ("a.txt", b"hello", "text/plain")})
    assert response.status_code == 400


def test_rejects_unsupported_format():
    with TestClient(app) as client:
        response = client.post("/predict", files={"image": ("a.gif", image_bytes(fmt="GIF", mode="P"), "image/gif")})
    assert response.status_code == 415

def post(data, name="a.jpg", content_type="image/jpeg"):
    with TestClient(app) as client:
        return client.post("/predict", files={"image": (name, data, content_type)})


def mpo_bytes():
    # 아이폰처럼 JPEG 두 장을 한 파일에 담은 MPO
    buffer = io.BytesIO()
    first = Image.new("RGB", (40, 20), (200, 120, 40))
    first.save(buffer, format="MPO", save_all=True, append_images=[Image.new("RGB", (10, 5))])
    return buffer.getvalue()


def test_accepts_iphone_multi_picture_jpeg():
    data = mpo_bytes()
    assert Image.open(io.BytesIO(data)).format == "MPO"
    response = post(data)
    assert response.status_code == 200
    assert (response.json()["width"], response.json()["height"]) == (40, 20)


def test_accepts_grayscale_and_cmyk_jpeg():
    for mode in ("L", "CMYK"):
        response = post(image_bytes(mode=mode, fmt="JPEG"))
        assert response.status_code == 200, mode


def test_accepts_palette_and_transparent_png():
    for mode in ("P", "LA", "RGBA"):
        response = post(image_bytes(mode=mode), name="a.png", content_type="image/png")
        assert response.status_code == 200, mode
