package com.redcat.autostart.api;

/**
 * Crafty APIへのリクエスト送信失敗やポーリングタイムアウト等のエラー詳細情報を保持するデータクラス。
 * コンソールへの詳細ログ出力および Discord へのエラー詳細通知に使用されます。
 */
public class DetailedErrorInfo {
    private final String craftyId;
    private final String serverId;
    private final String serverName;
    private final int statusCode;
    private final String reason;

    /**
     * @param craftyId エラーが発生した Crafty Controller のインスタンス識別子
     * @param serverId 対象サーバーのUUID/ID
     * @param serverName 対象サーバーの表示名
     * @param statusCode HTTPステータスコード (例外発生時は -1、タイムアウト時は 408 など)
     * @param reason エラーの詳細な理由または例外メッセージ
     */
    public DetailedErrorInfo(String craftyId, String serverId, String serverName, int statusCode, String reason) {
        this.craftyId = (craftyId != null) ? craftyId : "unknown";
        this.serverId = (serverId != null) ? serverId : "unknown";
        this.serverName = (serverName != null) ? serverName : "unknown";
        this.statusCode = statusCode;
        this.reason = (reason != null) ? reason : "Unknown error";
    }

    public String getCraftyId() {
        return craftyId;
    }

    public String getServerId() {
        return serverId;
    }

    public String getServerName() {
        return serverName;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getReason() {
        return reason;
    }
}
