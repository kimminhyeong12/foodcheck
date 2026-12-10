package com.foodcheck.foodcheck.analysis;

import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Component
public class PredictionClient {
    private final RestClient client;

    public PredictionClient(RestClient.Builder builder,
                            @Value("${ai.base-url}") String baseUrl,
                            @Value("${ai.read-timeout:90s}") Duration readTimeout) {
        var httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        // CPU 서버는 사진 한 장에 수십 초가 걸릴 수 있다
        requestFactory.setReadTimeout(readTimeout);
        this.client = builder.baseUrl(baseUrl).requestFactory(requestFactory).build();
    }

    /** @param box 사용자가 고른 영역. null이면 사진 전체를 분석한다 */
    public Prediction predict(MultipartFile image, RegionBox box) {
        var form = new LinkedMultiValueMap<String, Object>();
        form.add("image", image.getResource());
        if (box != null) {
            form.add("boxX", Double.toString(box.x()));
            form.add("boxY", Double.toString(box.y()));
            form.add("boxW", Double.toString(box.width()));
            form.add("boxH", Double.toString(box.height()));
        }

        try {
            Prediction result = client.post()
                    .uri("/predict")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .body(Prediction.class);
            if (result == null || result.heatmapDataUrl() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY, "분석 서버 응답에 히트맵이 없습니다.");
            }
            return result;
        } catch (ResourceAccessException e) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE, "분석 서버에 연결할 수 없거나 응답이 너무 늦습니다.", e);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().is4xxClientError()) {
                throw new ResponseStatusException(e.getStatusCode(), clientErrorMessage(e.getStatusCode().value()), e);
            }
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "분석 서버에서 오류가 발생했습니다.", e);
        } catch (RestClientException e) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY, "분석 서버 응답을 읽을 수 없습니다.", e);
        }
    }

    private static String clientErrorMessage(int status) {
        return switch (status) {
            case 413 -> "사진 용량이나 해상도가 너무 큽니다.";
            case 415 -> "JPG 또는 PNG 사진을 사용해주세요.";
            case 400 -> "선택 영역이나 사진을 확인해주세요.";
            default -> "업로드한 사진을 확인해주세요.";
        };
    }
}
