package com.redcat.autostart;

import com.google.inject.Inject;
import com.redcat.autostart.api.CraftyManager;
import com.redcat.autostart.api.DiscordClient;
import com.redcat.autostart.config.ConfigManager;
import com.redcat.autostart.integration.MaintenanceHook;
import com.redcat.autostart.task.StartSequenceTask;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PostLoginEvent;
import com.velocitypowered.api.plugin.Dependency;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.plugin.annotation.DataDirectory;
import com.velocitypowered.api.proxy.Player;
import com.velocitypowered.api.proxy.ProxyServer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.slf4j.Logger;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * VelocityRunCrafty プラグインのメインクラス。
 * Velocity プロキシの接続イベントを監視し、停止しているバックエンドサーバーが存在する場合に起動シーケンスを発動します。
 * Maintenance プラグイン連携によるメンテナンス時の抑制、指定プレイヤーのサイレント起動、
 * および全文字列の外部言語ファイル (language.yml) 連携を統括します。
 */
@Plugin(
        id = "velocityruncrafty",
        name = "VelocityRunCrafty",
        version = "3.0",
        authors = {"RedCat"},
        dependencies = {
                @Dependency(id = "maintenance", optional = true)
        }
)
public class AutoStartPlugin {
    private final ProxyServer proxy;
    private final Logger logger;
    private final ConfigManager cfg;
    private final CraftyManager craftyManager;
    private final DiscordClient discord;
    private final MaintenanceHook maintenanceHook;
    private final AtomicBoolean isStarting = new AtomicBoolean(false);

    @Inject
    public AutoStartPlugin(ProxyServer proxy, Logger logger, @DataDirectory Path data) throws Exception {
        this.proxy = proxy;
        this.logger = logger;
        this.cfg = new ConfigManager(data);
        this.craftyManager = new CraftyManager(cfg.getCraftyControllers());
        this.discord = new DiscordClient(cfg, logger);
        this.maintenanceHook = new MaintenanceHook(proxy);

        // プラグイン有効化ログを language.yml から取得して出力
        logger.info(cfg.getConsoleLog("plugin-enabled", Map.of("%version%", "3.0")));
    }

    /**
     * プレイヤーがプロキシへ接続した際に実行されるイベントリスナー。
     * メンテナンス中や全サーバー稼働中の場合は接続を妨げず、停止中サーバーが存在する場合のみ切断と起動処理を行います。
     */
    @Subscribe
    public void onPostLogin(PostLoginEvent event) {
        Player player = event.getPlayer();

        // 4.6 Maintenance プラグインが有効な場合はキックや起動タスクを一切行わず終了
        if (maintenanceHook.isMaintenanceActive()) {
            logger.info(cfg.getConsoleLog("maintenance-active", Map.of()));
            return;
        }

        // 4.1 登録サーバーの稼働確認: 停止中のサーバーが1台も存在しない場合は通常通りログインを許可
        boolean anyOffline = craftyManager.isAnyOffline(cfg.getTargetServers().values());
        if (!anyOffline) {
            return;
        }

        // 4.5.1 サイレント対象プレイヤーか判定 (大文字小文字を区別しない)
        boolean isSilent = cfg.isSilentPlayer(player.getUsername());
        if (isSilent) {
            logger.info(cfg.getConsoleLog("silent-player-login", Map.of("%player%", player.getUsername())));
        }

        // 停止中サーバーが存在するため、待機メッセージを表示してプレイヤーを一時的に切断
        String kickMsg = cfg.getMessage("starting", Map.of("%player%", player.getUsername()));
        player.disconnect(LegacyComponentSerializer.legacyAmpersand().deserialize(kickMsg));

        // 起動タスクの重複実行を防ぐため AtomicBoolean による排他制御を実施
        if (isStarting.compareAndSet(false, true)) {
            proxy.getScheduler().buildTask(this, () -> {
                try {
                    new StartSequenceTask(cfg, craftyManager, discord, logger, player.getUsername(), isSilent).run();
                } finally {
                    isStarting.set(false);
                }
            }).schedule();
        }
    }
}
