// 홈: 사진 선택 → 분석 요청 → 결과 화면으로 이동
(function () {
    const MAX_BYTES = 10 * 1024 * 1024;
    const ALLOWED_TYPES = ["image/jpeg", "image/png"];
    const PREVIEW_MAX_SIDE = 1280;

    const config = window.HOME;
    const csrfToken = document.querySelector('meta[name="_csrf"]').content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]').content;

    const dropZone = document.getElementById("dropZone");
    const galleryInput = document.getElementById("galleryInput");
    const emptyState = document.getElementById("emptyState");
    const preview = document.getElementById("preview");
    const fileName = document.getElementById("fileName");
    const analyzeButton = document.getElementById("analyzeButton");
    const analyzeArea = document.getElementById("analyzeArea");
    const statusText = document.getElementById("status");
    const loading = document.getElementById("loading");

    let selectedFile = null;
    let previewUrl = null;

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
        preview.src = previewUrl;
        preview.hidden = false;
        emptyState.hidden = true;
        fileName.textContent = file.name + " · 다른 사진을 고르려면 누르세요";
        fileName.hidden = false;
        analyzeArea.hidden = false;
        updateButton();
    }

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
            case 400: return "사진을 읽을 수 없어요. 다른 사진으로 시도해주세요.";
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
