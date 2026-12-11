package com.redcat.autostart.config;

/**
 * 監視および自動起動対象となる各バックエンドサーバーの設定を保持するデータクラス。
 * サーバー表示名、Crafty上のサーバーID、所属するCrafty Controller識別子、
 * および Discord 通知の有効/無効フラグを保持します。
 */
public class ServerTargetConfig {
    private final String name;
    private final String serverId;
    private final String craftyId;
    private final boolean notifyDiscord;

    /**
     * @param name サーバーの表示名 (例: "メイン鯖")
     * @param serverId Crafty Controller上のサーバーUUID/ID
     * @param craftyId 接続先となる Crafty Controller のインスタンス識別子
     * @param notifyDiscord このサーバーの起動完了時に Discord 通知を送信するかどうか
     */
    public ServerTargetConfig(String name, String serverId, String craftyId, boolean notifyDiscord) {
        this.name = name;
        this.serverId = serverId;
        this.craftyId = (craftyId != null && !craftyId.isBlank()) ? craftyId : "default";
        this.notifyDiscord = notifyDiscord;
    }

    public String getName() {
        return name;
    }

    public String getServerId() {
        return serverId;
    }

    public String getCraftyId() {
        return craftyId;
    }

    public boolean isNotifyDiscord() {
        return notifyDiscord;
    }
}
