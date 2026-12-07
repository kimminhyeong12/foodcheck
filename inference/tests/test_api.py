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