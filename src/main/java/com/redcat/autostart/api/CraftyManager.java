package com.redcat.autostart.api;

import com.redcat.autostart.config.CraftyControllerConfig;
import com.redcat.autostart.config.ServerTargetConfig;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * 複数の Crafty Controller インスタンス（CraftyClient）を統括管理するクラス。
 * 各バックエンドサーバーが属する Crafty Controller を判別し、適切なクライアントへ処理をルーティングします。
 */
public class CraftyManager {
    private final Map<String, CraftyClient> clients = new HashMap<>();

    /**
     * コンストラクタ: 設定されたすべての Crafty Controller インスタンスに対応する CraftyClient を生成・保持します。
     *
     * @param configs Controller識別子をキーとする設定マップ
     */
    public CraftyManager(Map<String, CraftyControllerConfig> configs) {
        for (Map.Entry<String, CraftyControllerConfig> entry : configs.entrySet()) {
            CraftyControllerConfig cfg = entry.getValue();
            clients.put(entry.getKey(), new CraftyClient(cfg.getId(), cfg.getUrl(), cfg.getApiKey(), cfg.isVerifyTls()));
        }
    }

    /**
     * 指定された識別子に対応する CraftyClient を返します。
     * 設定にない識別子や不整合がある場合は、先頭のクライアントをフォールバックとして返します。
     */
    public CraftyClient getClient(String craftyId) {
        CraftyClient client = clients.get(craftyId);
        if (client == null && !clients.isEmpty()) {
            return clients.values().iterator().next();
        }
        return client;
    }

    /**
     * 対象サーバーが稼働中（running）であるかを確認します。
     */
    public boolean isRunning(ServerTargetConfig target) {
        CraftyClient client = getClient(target.getCraftyId());
        if (client == null) {
            return false;
        }
        return client.isRunning(target.getServerId());
    }

    /**
     * 対象サーバーの起動リクエストを送信します。
     *
     * @return 成功時は null、失敗時は DetailedErrorInfo
     */
    public DetailedErrorInfo startServer(ServerTargetConfig target) {
        CraftyClient client = getClient(target.getCraftyId());
        if (client == null) {
            return new DetailedErrorInfo(target.getCraftyId(), target.getServerId(), target.getName(), -1, "No CraftyClient found for " + target.getCraftyId());
        }
        return client.startServer(target.getServerId(), target.getName());
    }

    /**
     * 登録されたサーバー群のうち、1台でも停止中（offline）のものがあるかを判定します。
     * プレイヤーログイン時に起動シーケンスをトリガーするかどうかの判定に使用します。
     */
    public boolean isAnyOffline(Collection<ServerTargetConfig> targets) {
        for (ServerTargetConfig target : targets) {
            if (!isRunning(target)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 登録されたすべてのサーバーが稼働中（running）であるかを判定します。
     */
    public boolean isAllRunning(Collection<ServerTargetConfig> targets) {
        return !isAnyOffline(targets);
    }
}
