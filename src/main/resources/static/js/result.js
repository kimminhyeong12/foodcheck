// 결과: 흑백 히트맵을 파랑(낮음) → 초록 → 노랑 → 빨강(높음) 색으로 겹쳐 보여주고, 겹친 이미지를 내려받는다
(function () {
    const config = window.RESULT;

    const photo = document.getElementById("photo");
    const heatmap = document.getElementById("heatmap");
    const tabVisual = document.getElementById("tabVisual");
    const tabPhoto = document.getElementById("tabPhoto");
    const visualControls = document.getElementById("visualControls");
    const downloadButton = document.getElementById("downloadButton");
    const helpToggle = document.querySelector(".help-toggle");
    const help = document.getElementById("scoreHelp");

    // 범례와 같은 색: 파랑(낮음) → 하늘 → 초록 → 노랑 → 주황 → 빨강(높음)
    const STOPS = [
        [59, 59, 255], [0, 200, 255], [63, 224, 122], [255, 225, 77], [255, 122, 26], [255, 32, 32]
    ];

    function jet(value) {
        const position = Math.max(0, Math.min(1, value)) * (STOPS.length - 1);
        const index = Math.min(Math.floor(position), STOPS.length - 2);
        const t = position - index;
        return STOPS[index].map((from, channel) =>
            Math.round(from + (STOPS[index + 1][channel] - from) * t));
    }

    async function drawHeatmap() {
        const source = new Image();
        source.src = config.heatmapUrl;
        await source.decode();
        heatmap.width = source.naturalWidth;
        heatmap.height = source.naturalHeight;
        const context = heatmap.getContext("2d");
        context.drawImage(source, 0, 0);
        const pixels = context.getImageData(0, 0, heatmap.width, heatmap.height);
        for (let i = 0; i < pixels.data.length; i += 4) {
            const value = pixels.data[i] / 255;
            const [red, green, blue] = jet(value);
            pixels.data[i] = red;
            pixels.data[i + 1] = green;
            pixels.data[i + 2] = blue;
            // 사진이 비쳐 보이도록 반투명하게, 의심이 높을수록 조금 더 진하게
            pixels.data[i + 3] = Math.round(255 * (0.4 + 0.3 * value));
        }
        context.putImageData(pixels, 0, 0);
    }

    function showTab(visual) {
        tabVisual.setAttribute("aria-selected", String(visual));
        tabPhoto.setAttribute("aria-selected", String(!visual));
        heatmap.hidden = !visual;
        visualControls.hidden = !visual;
    }

    async function download() {
        await photo.decode();
        const canvas = document.createElement("canvas");
        canvas.width = photo.naturalWidth;
        canvas.height = photo.naturalHeight;
        const context = canvas.getContext("2d");
        context.drawImage(photo, 0, 0);
        if (!heatmap.hidden) {
            context.drawImage(heatmap, 0, 0, canvas.width, canvas.height);
        }
        canvas.toBlob((blob) => {
            const link = document.createElement("a");
            link.href = URL.createObjectURL(blob);
            link.download = config.downloadName;
            link.click();
            setTimeout(() => URL.revokeObjectURL(link.href), 1000);
        }, "image/png");
    }

    tabVisual.addEventListener("click", () => showTab(true));
    tabPhoto.addEventListener("click", () => showTab(false));
    downloadButton.addEventListener("click", download);
    helpToggle.addEventListener("click", () => {
        help.hidden = !help.hidden;
        helpToggle.setAttribute("aria-expanded", String(!help.hidden));
    });

    drawHeatmap().catch(() => {
        visualControls.insertAdjacentHTML("beforebegin",
            '<p class="status-message error">히트맵을 불러오지 못했어요. 새로고침해주세요.</p>');
    });
})();
