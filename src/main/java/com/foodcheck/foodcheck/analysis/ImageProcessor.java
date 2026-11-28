package com.foodcheck.foodcheck.analysis;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Base64;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import org.springframework.stereotype.Component;

/** 분석기록 저장용으로 사진과 히트맵을 줄이고 다시 인코딩한다. */
@Component
public class ImageProcessor {
    static final int PHOTO_MAX_SIDE = 1280;
    static final int THUMBNAIL_MAX_SIDE = 240;
    /** 압축 폭탄을 막기 위해 디코딩 전에 크기를 확인한다 */
    static final long MAX_DECODE_PIXELS = 40_000_000L;

    public record StoredImages(byte[] photo, byte[] heatmap, byte[] thumbnail) {
    }

    /**
     * @param photoSource 브라우저가 회전을 적용해 줄인 JPEG (없으면 원본)
     * @param heatmapDataUrl 분석 서버가 돌려준 흑백 PNG data URL
     */
    public StoredImages prepare(byte[] photoSource, String heatmapDataUrl) {
        BufferedImage photo = fit(toRgb(read(photoSource)), PHOTO_MAX_SIDE);
        BufferedImage heatmap = read(decodeDataUrl(heatmapDataUrl));
        BufferedImage alignedHeatmap = resizeGray(heatmap, photo.getWidth(), photo.getHeight());
        BufferedImage thumbnail = fit(photo, THUMBNAIL_MAX_SIDE);
        return new StoredImages(jpeg(photo, 0.85f), png(alignedHeatmap), jpeg(thumbnail, 0.8f));
    }

    BufferedImage read(byte[] bytes) {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (input == null || !readers.hasNext()) {
                throw new InvalidImageException("이미지 파일을 읽을 수 없습니다.");
            }
            var reader = readers.next();
            try {
                reader.setInput(input, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > MAX_DECODE_PIXELS) {
                    throw new InvalidImageException("이미지 해상도가 너무 큽니다.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new InvalidImageException("이미지 파일을 읽을 수 없습니다.");
        }
    }

    static byte[] decodeDataUrl(String dataUrl) {
        int comma = dataUrl == null ? -1 : dataUrl.indexOf(',');
        if (comma < 0 || !dataUrl.startsWith("data:image/")) {
            throw new InvalidImageException("분석 서버의 히트맵 형식이 올바르지 않습니다.");
        }
        try {
            return Base64.getDecoder().decode(dataUrl.substring(comma + 1));
        } catch (IllegalArgumentException e) {
            throw new InvalidImageException("분석 서버의 히트맵 형식이 올바르지 않습니다.");
        }
    }

    /** 투명 영역은 흰 배경으로 합성하고 RGB로 바꾼다 (JPEG 저장용) */
    static BufferedImage toRgb(BufferedImage source) {
        if (source.getType() == BufferedImage.TYPE_INT_RGB) {
            return source;
        }
        var rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = rgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
        g.drawImage(source, 0, 0, null);
        g.dispose();
        return rgb;
    }

    /** 긴 변이 maxSide보다 크면 비율을 유지하며 줄인다 */
    static BufferedImage fit(BufferedImage source, int maxSide) {
        int width = source.getWidth();
        int height = source.getHeight();
        if (Math.max(width, height) <= maxSide) {
            return source;
        }
        double scale = (double) maxSide / Math.max(width, height);
        int newWidth = Math.max(1, (int) Math.round(width * scale));
        int newHeight = Math.max(1, (int) Math.round(height * scale));
        return draw(source, newWidth, newHeight, BufferedImage.TYPE_INT_RGB);
    }

    static BufferedImage resizeGray(BufferedImage source, int width, int height) {
        return draw(source, width, height, BufferedImage.TYPE_BYTE_GRAY);
    }

    private static BufferedImage draw(BufferedImage source, int width, int height, int type) {
        var target = new BufferedImage(width, height, type);
        Graphics2D g = target.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(source, 0, 0, width, height, null);
        g.dispose();
        return target;
    }

    static byte[] jpeg(BufferedImage image, float quality) {
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var out = new ByteArrayOutputStream();
        try (var stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(quality);
            writer.write(null, new IIOImage(image, null, null), param);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    static byte[] png(BufferedImage image) {
        var out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }
}
