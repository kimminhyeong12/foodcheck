import com.sun.net.httpserver.HttpServer;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

// 화면 확인용 가짜 추론 서버. 사진 내용과 관계없이 항상 같은 결과를 반환한다.
public class FakeInferenceServer {
    public static void main(String[] args) throws Exception {
        String json = """
                {"prediction":"forged","forgedScore":0.75,"width":400,"height":300,
                 "heatmapDataUrl":"data:image/png;base64,%s"}
                """.formatted(createHeatmap());
        byte[] body = json.getBytes(StandardCharsets.UTF_8);

        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8000), 0);
        server.createContext("/predict", exchange -> {
            try (exchange) {
                int size = exchange.getRequestBody().readAllBytes().length;
                System.out.println("요청 수신: " + size + " bytes");
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        System.out.println("가짜 추론 서버 실행 중: http://127.0.0.1:8000");
    }

    // 검은 배경 가운데에 흰 원이 있는 PNG
    private static String createHeatmap() throws Exception {
        var image = new BufferedImage(400, 300, BufferedImage.TYPE_BYTE_GRAY);
        var graphics = image.createGraphics();
        graphics.setColor(Color.WHITE);
        graphics.fillOval(150, 100, 100, 100);
        graphics.dispose();

        var output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return Base64.getEncoder().encodeToString(output.toByteArray());
    }
}