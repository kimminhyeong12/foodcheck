// 홈: 사진 선택 → 분석 요청 → 결과 화면으로 이동
(function () {
    const MAX_BYTES = 10 * 1024 * 1024;
    const ALLOWED_TYPES = ["image/jpeg", "image/png"];
    const PREVIEW_MAX_SIDE = 1280;
    // 사진 전체 분석은 성능이 낮아서 영역을 골라야 분석할 수 있게 한다 (false면 선택 없이도 분석)
    const REGION_REQUIRED = true;
    // 화면에서 이보다 작은 네모는 실수로 누른 것으로 본다 (px)
    const MIN_REGION_PX = 16;

    const config = window.HOME;
    const csrfToken = document.querySelector('meta[name="_csrf"]').content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;

    const dropZone = document.getElementById("dropZone");
    const galleryInput = document.getElementById("galleryInput");
    const analyzeButton = document.getElementById("analyzeButton");
    const analyzeArea = document.getElementById("analyzeArea");
    const statusText = document.getElementById("status");
    const loading = document.getElementById("loading");
    const regionEditor = document.getElementById("regionEditor");
    const regionStage = document.getElementById("regionStage");
    const regionPhoto = document.getElementById("regionPhoto");
    const regionBox = document.getElementById("regionBox");
    const clearRegion = document.getElementById("clearRegion");

    let selectedFile = null;
    let previewUrl = null;
    // 선택 영역: 사진 크기에 대한 0~1 비율 {x, y, width, height}. 없으면 null
    let region = null;
    let dragStart = null;

    function showStatus(message, isError) {
        statusText.textContent = message || "";
        statusText.classList.toggle("error", Boolean(isError));
    }

    function updateButton() {
        if (!analyzeButton) {
            return;
        }
        if (config.credits === 0) {
            analyzeButton.disabled = true;
            analyzeButton.textContent = "남은 분석 횟수가 없어요";
        } else if (!selectedFile) {
            analyzeButton.disabled = true;
            analyzeButton.textContent = "분석하기";
        } else if (REGION_REQUIRED && !region) {
            analyzeButton.disabled = true;
            analyzeButton.textContent = "의심 부분을 먼저 선택하세요";
        } else {
            analyzeButton.disabled = false;
            analyzeButton.textContent = "분석하기";
        }
    }

    function selectFile(file) {
        showStatus("");
        if (!file) {
            return;
        }
        if (!ALLOWED_TYPES.includes(file.type)) {
            showStatus("JPG 또는 PNG 사진만 분석할 수 있어요.", true);
            return;
        }
        if (file.size > MAX_BYTES) {
            showStatus("사진은 10MB 이하만 올릴 수 있어요.", true);
            return;
        }

        selectedFile = file;
        if (previewUrl) {
            URL.revokeObjectURL(previewUrl);
        }
        previewUrl = URL.createObjectURL(file);
        // 업로드 상자 대신 영역 선택 화면을 보여준다
        regionPhoto.src = previewUrl;
        dropZone.hidden = true;
        regionEditor.hidden = false;
        setRegion(null);
        analyzeArea.hidden = false;
        updateButton();
    }

    // ---------- 영역 선택 ----------

    // 화면 좌표를 사진 기준 0~1 비율로 바꾼다. 브라우저가 보여주는 사진은 EXIF 회전이 적용된 상태라
    // 서버(회전 적용 후 자르기)와 같은 기준이 된다.
    function pointAt(event) {
        const rect = regionPhoto.getBoundingClientRect();
        return {
            x: Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width)),
            y: Math.min(1, Math.max(0, (event.clientY - rect.top) / rect.height))
        };
    }

    function boxBetween(a, b) {
        return {
            x: Math.min(a.x, b.x), y: Math.min(a.y, b.y),
            width: Math.abs(a.x - b.x), height: Math.abs(a.y - b.y)
        };
    }

    function drawBox(box) {
        regionBox.hidden = !box;
        if (box) {
            regionBox.style.left = box.x * 100 + "%";
            regionBox.style.top = box.y * 100 + "%";
            regionBox.style.width = box.width * 100 + "%";
            regionBox.style.height = box.height * 100 + "%";
        }
    }

    function setRegion(box) {
        region = box;
        drawBox(box);
        clearRegion.hidden = !box;
        updateButton();
    }

    regionStage.addEventListener("pointerdown", (event) => {
        if (!selectedFile) {
            return;
        }
        event.preventDefault();
        regionStage.setPointerCapture(event.pointerId);
        dragStart = pointAt(event);
        setRegion(null);
        showStatus("");
    });
    regionStage.addEventListener("pointermove", (event) => {
        if (dragStart) {
            drawBox(boxBetween(dragStart, pointAt(event)));
        }
    });
    function finishDrag(event) {
        if (!dragStart) {
            return;
        }
        const box = boxBetween(dragStart, pointAt(event));
        dragStart = null;
        const rect = regionPhoto.getBoundingClientRect();
        if (box.width * rect.width < MIN_REGION_PX || box.height * rect.height < MIN_REGION_PX) {
            setRegion(null);
            showStatus("영역을 조금 더 크게 드래그해주세요.", true);
            return;
        }
        setRegion(box);
    }
    regionStage.addEventListener("pointerup", finishDrag);
    regionStage.addEventListener("pointercancel", finishDrag);
    clearRegion.addEventListener("click", () => setRegion(null));

    galleryInput.addEventListener("change", () => selectFile(galleryInput.files[0]));

    // PC에서는 사진을 끌어다 놓을 수도 있다
    ["dragenter", "dragover"].forEach((type) => dropZone.addEventListener(type, (event) => {
        event.preventDefault();
        dropZone.classList.add("dragover");
    }));
    ["dragleave", "drop"].forEach((type) => dropZone.addEventListener(type, (event) => {
        event.preventDefault();
        dropZone.classList.remove("dragover");
    }));
    dropZone.addEventListener("drop", (event) => selectFile(event.dataTransfer.files[0]));

    // 기록 저장용 미리보기: 휴대폰 회전 정보를 적용하고 줄인 JPEG. 위치 정보(EXIF)도 빠진다.
    async function makePreview(file) {
        try {
            const bitmap = await createImageBitmap(file, { imageOrientation: "from-image" });
            const scale = Math.min(1, PREVIEW_MAX_SIDE / Math.max(bitmap.width, bitmap.height));
            const canvas = document.createElement("canvas");
            canvas.width = Math.round(bitmap.width * scale);
            canvas.height = Math.round(bitmap.height * scale);
            const context = canvas.getContext("2d");
            context.fillStyle = "#fff";
            context.fillRect(0, 0, canvas.width, canvas.height);
            context.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
            bitmap.close();
            return await new Promise((resolve) => canvas.toBlob(resolve, "image/jpeg", 0.85));
        } catch (error) {
            return null; // 만들지 못하면 서버가 원본으로 대신 만든다
        }
    }

    function errorMessage(status) {
        switch (status) {
            case 400: return "사진이나 선택 영역을 확인해주세요.";
            case 402: return "남은 분석 횟수가 없어요.";
            case 403: return "보안 정보가 만료되었어요. 페이지를 새로고침한 뒤 다시 시도해주세요.";
            case 413: return "사진 용량이나 해상도가 너무 커요.";
            case 415: return "JPG 또는 PNG 사진을 사용해주세요.";
            case 503: return "분석 서버에 연결할 수 없어요. 잠시 후 다시 시도해주세요.";
            default: return "분석 중 오류가 발생했어요.";
        }
    }

    async function analyze() {
        if (!selectedFile) {
            return;
        }
        loading.hidden = false;
        analyzeButton.disabled = true;
        showStatus("");

        try {
            const form = new FormData();
            form.append("image", selectedFile);
            if (region) {
                form.append("boxX", String(region.x));
                form.append("boxY", String(region.y));
                form.append("boxW", String(region.width));
                form.append("boxH", String(region.height));
            }
            const previewBlob = await makePreview(selectedFile);
            if (previewBlob) {
                form.append("preview", previewBlob, "preview.jpg");
            }

            const response = await fetch(config.analysisUrl, {
                method: "POST",
                headers: { [csrfHeader]: csrfToken },
                body: form
            });
            if (response.status === 401) {
                window.location.href = config.loginUrl;
                return;
            }
            const data = await response.json().catch(() => ({}));
            if (!response.ok) {
                if (response.status === 402) {
                    config.credits = 0;
                }
                throw new Error(data.message || errorMessage(response.status));
            }
            window.location.href = data.resultUrl;
        } catch (error) {
            loading.hidden = true;
            updateButton();
            showStatus(error instanceof TypeError
                ? "요청을 보내지 못했어요. 인터넷 연결을 확인해주세요."
                : error.message, true);
        }
    }

    if (analyzeButton) {
        analyzeButton.addEventListener("click", analyze);
    }
    updateButton();

    // 뒤로 가기로 돌아왔을 때 분석 중 화면이 남지 않게 한다
    window.addEventListener("pageshow", () => {
        loading.hidden = true;
        updateButton();
    });
})();
