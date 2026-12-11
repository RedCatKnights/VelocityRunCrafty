package com.redcat.autostart.task;

import com.redcat.autostart.api.CraftyManager;
import com.redcat.autostart.api.DetailedErrorInfo;
import com.redcat.autostart.api.DiscordClient;
import com.redcat.autostart.config.ConfigManager;
import com.redcat.autostart.config.ServerTargetConfig;
import org.slf4j.Logger;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * バックエンドサーバーの自動起動シーケンスを管理・実行する非同期タスク。
 * 各サーバーを個別に確認し、停止中のサーバーのみ起動リクエストを送信します。
 * また、サーバーごとのシャットダウン時間ズレを考慮し、全タスク完了後に再チェックと追い起動を行います。
 */
public class StartSequenceTask implements Runnable {
    private final ConfigManager cfg;
    private final CraftyManager crafty;
    private final DiscordClient discord;
    private final Logger logger;
    private final String triggeringPlayer;
    private final boolean isSilent;

    /**
     * @param cfg 設定マネージャー
     * @param crafty Crafty統合マネージャー
     * @param discord Discord通知クライアント
     * @param logger プラグインロガー
     * @param triggeringPlayer 起動をトリガーしたプレイヤーのMCID
     * @param isSilent サイレント起動フラグ (true の場合 Discord 通知を一切送信しない)
     */
    public StartSequenceTask(ConfigManager cfg, CraftyManager crafty, DiscordClient discord, Logger logger, String triggeringPlayer, boolean isSilent) {
        this.cfg = cfg;
        this.crafty = crafty;
        this.discord = discord;
        this.logger = logger;
        this.triggeringPlayer = triggeringPlayer;
        this.isSilent = isSilent;
    }

    @Override
    public void run() {
        // 短時間での連続実行による連投を防ぐため、Discord通知のクールダウン状態を判定
        boolean cooldownActive = discord.isCooldownActive();
        if (cooldownActive && !isSilent) {
            String logMsg = cfg.getConsoleLog("cooldown-active", Map.of("%cooldown%", String.valueOf(cfg.getDiscordCooldownSeconds())));
            logger.info(logMsg);
        }

        // 起動プロセスの開始通知を Discord へ送信 (サイレントまたはクールダウン時は内部で抑制)
        discord.sendProcessStarted(triggeringPlayer, isSilent, cooldownActive);

        Collection<ServerTargetConfig> servers = cfg.getTargetServers().values();
        int success = 0;
        int attempted = 0;

        int startDelay = cfg.getStartDelaySeconds();
        int interval = cfg.getCheckIntervalSeconds();
        int maxRetries = cfg.getMaxRetries();

        // 4.1 登録サーバーの個別確認と未起動サーバーの起動処理
        for (ServerTargetConfig server : servers) {
            Map<String, String> serverPlaceholders = Map.of(
                    "%server_name%", server.getName(),
                    "%server_id%", server.getServerId(),
                    "%crafty_id%", server.getCraftyId()
            );

            logger.info(cfg.getConsoleLog("checking-server", serverPlaceholders));

            // すでに起動しているサーバーはスキップ（個別スキップ仕様）
            if (crafty.isRunning(server)) {
                logger.info(cfg.getConsoleLog("server-already-running", serverPlaceholders));
                // すでに稼働中のためスキップした旨を Discord へ通知
                discord.sendServerSkipped(server.getName(), server.isNotifyDiscord(), isSilent, cooldownActive);
                continue;
            }

            // 停止中サーバーに対する起動処理を開始
            attempted++;
            logger.info(cfg.getConsoleLog("server-starting", serverPlaceholders));

            DetailedErrorInfo startError = crafty.startServer(server);
            if (startError != null) {
                // 起動リクエスト送信自体に失敗した場合は詳細エラーを記録・通知
                handleError(startError);
            }

            // 起動コマンド送信後の初期待機時間 (start-delay-seconds)
            if (startDelay > 0) {
                try {
                    TimeUnit.SECONDS.sleep(startDelay);
                } catch (InterruptedException e) {
                    break;
                }
            }

            boolean running = false;
            // 最大リトライ回数分だけ、指定間隔で起動完了(running)をポーリング確認
            for (int i = 0; i < maxRetries; i++) {
                if (crafty.isRunning(server)) {
                    running = true;
                    break;
                }
                try {
                    TimeUnit.SECONDS.sleep(interval);
                } catch (InterruptedException e) {
                    break;
                }
            }

            if (running) {
                logger.info(cfg.getConsoleLog("server-started-success", serverPlaceholders));
                // サーバーごとの通知設定(notify_discord)および全体設定を考慮して通知
                discord.sendServerStarted(server.getName(), server.isNotifyDiscord(), isSilent, cooldownActive);
                success++;
            } else {
                // 最大試行回数に達しても起動が確認できなかった場合のタイムアウト処理
                Map<String, String> timeoutParams = Map.of(
                        "%server_name%", server.getName(),
                        "%server_id%", server.getServerId(),
                        "%crafty_id%", server.getCraftyId(),
                        "%max_retries%", String.valueOf(maxRetries)
                );
                logger.warn(cfg.getConsoleLog("server-start-timeout", timeoutParams));

                DetailedErrorInfo timeoutError = new DetailedErrorInfo(
                        server.getCraftyId(), server.getServerId(), server.getName(), 408, "Polling timeout after " + (maxRetries * interval) + " seconds"
                );
                handleError(timeoutError);
            }
        }

        // 4.2 全タスク完了後の全体再チェックと追い起動
        // サーバーごとのシャットダウン時間ズレにより、処理中に停止したサーバーが存在しないか確認
        logger.info(cfg.getConsoleLog("post-check-start", Map.of()));
        for (ServerTargetConfig server : servers) {
            if (!crafty.isRunning(server)) {
                Map<String, String> restartParams = Map.of(
                        "%server_name%", server.getName(),
                        "%server_id%", server.getServerId(),
                        "%crafty_id%", server.getCraftyId()
                );
                logger.info(cfg.getConsoleLog("post-check-restart", restartParams));
                // オフラインになっていたサーバーに対して最後に起動リクエストを送信
                crafty.startServer(server);
            }
        }

        // すべての対象サーバーに対する起動完了・スキップ通知が完全に完了した後に最終結果通知を送信
        if (attempted > 0) {
            // 先行メッセージの登録完了と Discord UI 側でのタイムスタンプ順序を確実に担保するため待機 (1秒)
            try {
                TimeUnit.MILLISECONDS.sleep(1000);
            } catch (InterruptedException ignored) {}

            String payloadKey = (success == attempted) ? "all-started" : (success > 0 ? "partial-success" : "all-failed");
            Map<String, String> resultParams = Map.of(
                    "%success%", String.valueOf(success),
                    "%attempted%", String.valueOf(attempted)
            );
            discord.sendFinalResult(payloadKey, resultParams, isSilent, cooldownActive);
        }
    }

    /**
     * 失敗・タイムアウト発生時に設定に基づいて詳細エラーログを出力し、Discordへ通知します。
     */
    private void handleError(DetailedErrorInfo error) {
        if (cfg.isDetailedErrorConsole()) {
            Map<String, String> logParams = Map.of(
                    "%crafty_id%", error.getCraftyId(),
                    "%server_name%", error.getServerName(),
                    "%server_id%", error.getServerId(),
                    "%status_code%", String.valueOf(error.getStatusCode()),
                    "%reason%", error.getReason()
            );
            if (error.getStatusCode() > 0) {
                logger.error(cfg.getConsoleLog("error-crafty-status", logParams));
            } else {
                logger.error(cfg.getConsoleLog("error-crafty-request", logParams));
            }
        }
        if (cfg.isDetailedErrorDiscord()) {
            discord.sendErrorDetail(error, isSilent, discord.isCooldownActive());
        }
    }
}
