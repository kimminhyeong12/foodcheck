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
        // 영역 분석이면 분석한 영역 밖은 색을 칠하지 않는다
        const area = config.region && {
            left: Math.round(config.region.x * heatmap.width),
            top: Math.round(config.region.y * heatmap.height),
            right: Math.round((config.region.x + config.region.width) * heatmap.width),
            bottom: Math.round((config.region.y + config.region.height) * heatmap.height)
        };
        for (let i = 0; i < pixels.data.length; i += 4) {
            if (area) {
                const x = (i / 4) % heatmap.width;
                const y = Math.floor(i / 4 / heatmap.width);
                if (x < area.left || x >= area.right || y < area.top || y >= area.bottom) {
                    pixels.data[i + 3] = 0;
                    continue;
                }
            }
            const value = pixels.data[i] / 255;
            const [red, green, blue] = jet(value);
            pixels.data[i] = red;
            pixels.data[i + 1] = green;
            pixels.data[i + 2] = blue;
            // 사진이 비쳐 보이도록 반투명하게, 의심이 높을수록 조금 더 진하게
            pixels.data[i + 3] = Math.round(255 * (0.4 + 0.3 * value));
        }
        context.putImageData(pixels, 0, 0);

        if (area) {
            // 분석한 영역 테두리 (다운로드 이미지에도 그대로 들어간다)
            const line = Math.max(2, Math.round(heatmap.width / 200));
            context.strokeStyle = "#12924f";
            context.lineWidth = line;
            context.strokeRect(area.left + line / 2, area.top + line / 2,
                area.right - area.left - line, area.bottom - area.top - line);
        }
    }

    function showTab(visual) {
        tabVisual.setAttribute("aria-selected", String(visual));
        tabPhoto.setAttribute("aria-selected", String(!visual));
        heatmap.hidden = !visual;
        visualControls.hidden = !visual;
    }

    // 다운로드 이미지 아래 띠에 쓰는 단계별 색 (app.css의 level 색과 같다)
    const LEVEL_COLORS = { low: "#0b6b39", medium: "#b26a00", high: "#c62828" };

    // 사진 아래에 서비스 이름, 점수(또는 안내 문구), 분석 시각을 그린다
    function drawFooter(context, width, top, height, scale) {
        const pad = 16 * scale;
        const maxWidth = width - pad * 2;
        context.fillStyle = "#ffffff";
        context.fillRect(0, top, width, height);
        context.textBaseline = "top";

        context.fillStyle = "#1d1d1f";
        context.font = `800 ${15 * scale}px Pretendard, sans-serif`;
        context.fillText("DeliverReal", pad, top + pad, maxWidth);

        context.font = `700 ${14 * scale}px Pretendard, sans-serif`;
        if (config.verdict && config.suspected) {
            context.fillStyle = "#b26a00";
            context.fillText(`편집 의심 신호 감지 · 모델 판별 점수 ${config.modelScore}`,
                pad, top + pad + 22 * scale, maxWidth);
        } else if (config.verdict) {
            context.fillStyle = "#555555";
            context.fillText("뚜렷한 편집 의심 신호가 감지되지 않았습니다.",
                pad, top + pad + 22 * scale, maxWidth);
        } else if (config.scored) {
            context.fillStyle = LEVEL_COLORS[config.levelClass] || "#1d1d1f";
            context.fillText(`AI 조작 가능성 ${config.score}% · ${config.levelTitle}`,
                pad, top + pad + 22 * scale, maxWidth);
        } else {
            context.fillStyle = "#555555";
            context.fillText("모델 반응 영역입니다. 원본과 비교해 확인하세요.",
                pad, top + pad + 22 * scale, maxWidth);
        }

        context.fillStyle = "#888888";
        context.font = `500 ${12 * scale}px Pretendard, sans-serif`;
        context.fillText(config.analyzedAt, pad, top + pad + 44 * scale, maxWidth);
    }

    async function download() {
        await photo.decode();
        await document.fonts.ready; // Pretendard 글꼴이 로드된 뒤 그린다
        const width = photo.naturalWidth;
        const height = photo.naturalHeight;
        // 사진이 커도 글자가 작아 보이지 않도록 폭 400px 기준으로 키운다
        const scale = width / 400;
        const footerHeight = Math.round(88 * scale);

        const canvas = document.createElement("canvas");
        canvas.width = width;
        canvas.height = height + footerHeight;
        const context = canvas.getContext("2d");
        context.drawImage(photo, 0, 0);
        if (!heatmap.hidden) {
            context.drawImage(heatmap, 0, 0, width, height);
        }
        drawFooter(context, width, height, footerHeight, scale);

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
