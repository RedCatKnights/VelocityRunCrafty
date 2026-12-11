package com.redcat.autostart.config;

/**
 * 個々の Crafty Controller インスタンスの接続設定を保持するデータクラス。
 * 複数台の Crafty Controller 運用に対応するため、インスタンスごとの接続先URL、APIキー、
 * および TLS 証明書検証の有効/無効設定をカプセル化します。
 */
public class CraftyControllerConfig {
    private final String id;
    private final String url;
    private final String apiKey;
    private final boolean verifyTls;

    /**
     * @param id インスタンス識別名（例: "default", "secondary"）
     * @param url CraftyのベースURL
     * @param apiKey Crafty APIアクセストークン
     * @param verifyTls TLS証明書検証を行うかどうか (自己署名等の場合は false)
     */
    public CraftyControllerConfig(String id, String url, String apiKey, boolean verifyTls) {
        this.id = id;
        this.url = url;
        this.apiKey = apiKey;
        this.verifyTls = verifyTls;
    }

    public String getId() {
        return id;
    }

    public String getUrl() {
        return url;
    }

    public String getApiKey() {
        return apiKey;
    }

    public boolean isVerifyTls() {
        return verifyTls;
    }
}
