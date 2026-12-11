package com.redcat.autostart.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import javax.net.ssl.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.cert.X509Certificate;
import java.time.Duration;

/**
 * 1台の Crafty Controller インスタンスと REST API 通信を行うクライアントクラス。
 * 設定に応じた TLS 証明書検証の有効/無効切り替えに対応し、サーバー起動と稼働状態の取得を担当します。
 */
public class CraftyClient {
    private final String id;
    private final String url;
    private final String apiKey;
    private final boolean verifyTls;
    private final HttpClient client;

    /**
     * コンストラクタ: インスタンス設定に基づき HTTP クライアントを初期化します。
     *
     * @param id インスタンス識別名
     * @param url CraftyのベースURL
     * @param apiKey APIアクセストークン
     * @param verifyTls TLS証明書検証を行うかどうか (自己署名等の場合は false)
     */
    public CraftyClient(String id, String url, String apiKey, boolean verifyTls) {
        this.id = id;
        this.url = (url != null) ? url.replaceAll("/$", "") : "";
        this.apiKey = (apiKey != null) ? apiKey : "";
        this.verifyTls = verifyTls;
        this.client = verifyTls ? createSecureClient() : createInsecureClient();
    }

    public String getId() {
        return id;
    }

    public String getUrl() {
        return url;
    }

    public boolean isVerifyTls() {
        return verifyTls;
    }

    /**
     * TLS証明書検証を行う標準の HttpClient を生成します（verify_tls: true の場合）。
     */
    private HttpClient createSecureClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /**
     * SSL証明書およびホスト名検証をスキップする HttpClient を生成します（verify_tls: false の場合）。
     * 自己署名証明書や内部IPアドレス等を利用している環境で接続エラーを防ぐために必要です。
     */
    private HttpClient createInsecureClient() {
        try {
            System.setProperty("jdk.internal.httpclient.disableHostnameVerification", "true");
            TrustManager[] trustAllCerts = new TrustManager[]{
                    new X509TrustManager() {
                        public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                        public void checkClientTrusted(X509Certificate[] c, String a) {}
                        public void checkServerTrusted(X509Certificate[] c, String a) {}
                    }
            };
            SSLContext sc = SSLContext.getInstance("TLS");
            sc.init(null, trustAllCerts, new java.security.SecureRandom());
            return HttpClient.newBuilder()
                    .sslContext(sc)
                    .connectTimeout(Duration.ofSeconds(10))
                    .build();
        } catch (Exception e) {
            throw new RuntimeException("Insecure HttpClient initialization failed for " + id, e);
        }
    }

    /**
     * サーバーの起動コマンドを Crafty API へ POST 送信します。
     *
     * @param serverId 対象サーバーのUUID/ID
     * @param serverName 対象サーバーの表示名
     * @return 成功時は null、失敗時は DetailedErrorInfo を返します
     */
    public DetailedErrorInfo startServer(String serverId, String serverName) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url + "/api/v2/servers/" + serverId + "/action/start_server"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString("{}"))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                return null;
            }
            return new DetailedErrorInfo(id, serverId, serverName, response.statusCode(), "HTTP status " + response.statusCode() + ": " + response.body());
        } catch (Exception e) {
            return new DetailedErrorInfo(id, serverId, serverName, -1, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /**
     * サーバーの統計情報を取得し、現在稼働中(running == true)であるかを判定します。
     *
     * @param serverId 対象サーバーのUUID/ID
     * @return サーバーが起動中であれば true、停止中または通信失敗時は false
     */
    public boolean isRunning(String serverId) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url + "/api/v2/servers/" + serverId + "/stats"))
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return false;
            }

            // APIレスポンス内の {"data": {"running": true}} 階層を解析
            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            if (root.has("data") && root.get("data").isJsonObject()) {
                JsonObject data = root.getAsJsonObject("data");
                return data.has("running") && data.get("running").getAsBoolean();
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }
}
