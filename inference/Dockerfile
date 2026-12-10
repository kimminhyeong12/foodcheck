# Python 모델 서버 (Railway 서비스 "python", Root Directory: /inference)
FROM python:3.10-slim
WORKDIR /app

# 기본 이미지의 오래된 pip는 PyTorch 저장소의 패키지 이름을 잘못 읽어 실패하므로 먼저 올린다
# GPU용 torch는 너무 크므로 CPU 전용을 먼저 설치한다
RUN pip install --no-cache-dir --upgrade pip \
 && pip install --no-cache-dir torch --index-url https://download.pytorch.org/whl/cpu
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app app
COPY food_pscc food_pscc
COPY food_region food_region
COPY weights weights

# 서버의 CPU 수보다 많은 스레드를 쓰지 않도록 제한한다
# region: 선택 영역 확대 분석(B·6) / pscc: 사진 전체 분석(이전 모델)
ENV DETECTOR=region \
    OMP_NUM_THREADS=2 \
    PYTHONUNBUFFERED=1

# Railway 내부망은 IPv4와 IPv6를 모두 쓴다.
# --host "" 는 두 주소 체계 모두에서 받는다 (:: 는 IPv6 전용이라 IPv4 연결이 거부된다)
CMD ["sh", "-c", "exec uvicorn app.main:app --host '' --port ${PORT:-8000}"]
