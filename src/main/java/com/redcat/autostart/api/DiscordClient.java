package com.redcat.autostart.api;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.redcat.autostart.config.ConfigManager;
import org.slf4j.Logger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Discord Webhook への通知送信を安全かつ柔軟に制御するクライアントクラス。
 * Gson による確実な JSON エスケープ、クールダウン判定、サイレントモード判定、
 * 通知タイミング別およびサーバー別の ON/OFF 制御を担当します。
 */
public class DiscordClient {
    private static final Gson GSON = new Gson();
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ConfigManager configManager;
    private final Logger logger;

    // 前回の通知シーケンス実行タイムスタンプ (ミリ秒)
    private final AtomicLong lastNotificationTime = new AtomicLong(0);

    public DiscordClient(ConfigManager configManager, Logger logger) {
        this.configManager = configManager;
        this.logger = logger;
    }

    /**
     * 前回の通知からクールダウン時間内であるかを判定します。
     * 短時間の連続接続による Discord チャンネルへの過剰な通知連投を抑制するために使用します。
     *
     * @return クールダウン中（通知を抑制すべき）であれば true
     */
    public boolean isCooldownActive() {
        int cooldownSeconds = configManager.getDiscordCooldownSeconds();
        if (cooldownSeconds <= 0) {
            return false;
        }
        long elapsed = System.currentTimeMillis() - lastNotificationTime.get();
        return elapsed < (cooldownSeconds * 1000L);
    }

    /**
     * 通知送信成功時に前回の送信タイムスタンプを更新します。
     */
    public void markNotificationSent() {
        lastNotificationTime.set(System.currentTimeMillis());
    }

    /**
     * 起動プロセス開始の通知を送信します。
     *
     * @param playerName トリガーとなったプレイヤー名
     * @param isSilent サイレント対象プレイヤーによる起動か
     * @param isSuppressedByCooldown クールダウンによって抑制されているか
     */
    public void sendProcessStarted(String playerName, boolean isSilent, boolean isSuppressedByCooldown) {
        if (!shouldSend(isSilent, isSuppressedByCooldown) || !configManager.isNotificationProcessStarted()) {
            return;
        }
        String content = configManager.getDiscordPayload("process-started", Map.of("%player%", playerName));
        sendRaw(content);
        markNotificationSent();
    }

    /**
     * すでに稼働中のサーバーをスキップした際の通知を送信します。
     *
     * @param serverName サーバー表示名
     * @param serverNotifyAllowed サーバー設定の notify_discord が true か
     * @param isSilent サイレント対象プレイヤーによる起動か
     * @param isSuppressedByCooldown クールダウンによって抑制されているか
     */
    public void sendServerSkipped(String serverName, boolean serverNotifyAllowed, boolean isSilent, boolean isSuppressedByCooldown) {
        if (!shouldSend(isSilent, isSuppressedByCooldown) || !configManager.isNotificationServerSkipped() || !serverNotifyAllowed) {
            return;
        }
        String content = configManager.getDiscordPayload("server-skipped", Map.of("%server_name%", serverName));
        sendRaw(content);
        markNotificationSent();
    }

    /**
     * 各バックエンドサーバーの起動完了通知を送信します。
     *
     * @param serverName サーバー表示名
     * @param serverNotifyAllowed サーバー設定の notify_discord が true か
     * @param isSilent サイレント対象プレイヤーによる起動か
     * @param isSuppressedByCooldown クールダウンによって抑制されているか
     */
    public void sendServerStarted(String serverName, boolean serverNotifyAllowed, boolean isSilent, boolean isSuppressedByCooldown) {
        if (!shouldSend(isSilent, isSuppressedByCooldown) || !configManager.isNotificationServerStarted() || !serverNotifyAllowed) {
            return;
        }
        String content = configManager.getDiscordPayload("server-started", Map.of("%server_name%", serverName));
        sendRaw(content);
        markNotificationSent();
    }

    /**
     * 全体の起動処理完了結果 (all-started / partial-success / all-failed) を送信します。
     *
     * @param payloadKey language.yml 内のキー名
     * @param placeholders プレースホルダー置換マップ
     * @param isSilent サイレント対象プレイヤーによる起動か
     * @param isSuppressedByCooldown クールダウンによって抑制されているか
     */
    public void sendFinalResult(String payloadKey, Map<String, String> placeholders, boolean isSilent, boolean isSuppressedByCooldown) {
        if (!shouldSend(isSilent, isSuppressedByCooldown) || !configManager.isNotificationFinalResult()) {
            return;
        }
        String content = configManager.getDiscordPayload(payloadKey, placeholders);
        sendRaw(content);
        markNotificationSent();
    }

    /**
     * 起動リクエスト失敗やポーリングタイムアウト時の詳細エラー情報を送信します。
     *
     * @param error エラー詳細オブジェクト
     * @param isSilent サイレント対象プレイヤーによる起動か
     * @param isSuppressedByCooldown クールダウンによって抑制されているか
     */
    public void sendErrorDetail(DetailedErrorInfo error, boolean isSilent, boolean isSuppressedByCooldown) {
        if (!shouldSend(isSilent, isSuppressedByCooldown) || !configManager.isDetailedErrorDiscord()) {
            return;
        }
        Map<String, String> placeholders = Map.of(
                "%server_name%", error.getServerName(),
                "%server_id%", error.getServerId(),
                "%crafty_id%", error.getCraftyId(),
                "%status_code%", String.valueOf(error.getStatusCode()),
                "%reason%", error.getReason()
        );
        String content = configManager.getDiscordPayload("error-detail", placeholders);
        sendRaw(content);
        markNotificationSent();
    }

    /**
     * Discord通知を行う前提条件（全体有効、サイレント非対象、クールダウン非対象、URL有効性）を総合判定します。
     */
    private boolean shouldSend(boolean isSilent, boolean isSuppressedByCooldown) {
        if (!configManager.isDiscordEnabled()) {
            return false;
        }
        if (isSilent) {
            return false;
        }
        if (isSuppressedByCooldown) {
            return false;
        }
        String webhookUrl = configManager.getDiscordWebhookUrl();
        return webhookUrl != null && !webhookUrl.isBlank() && !webhookUrl.contains("...");
    }

    /**
     * Gson を使用して安全に JSON を構築し、Webhook へ同期 POST 送信します。
     * Discord 側での登録完了 (HTTP 200/204) を確実に待機してから後続処理へ進むことで、
     * 非同期送信時のパケット競合によるメッセージ表示順序の逆転（最終通知の先行表示など）を完全に防止します。
     */
    private synchronized void sendRaw(String content) {
        if (content == null || content.isBlank()) {
            return;
        }
        try {
            JsonObject json = new JsonObject();
            json.addProperty("content", content);
            String requestBody = GSON.toJson(json);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(configManager.getDiscordWebhookUrl()))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            // 同期送信を行い、Discord 側での受信・登録完了を待機
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            // Discord API のレート制限 (429) が発生した場合は Retry-After 分待機して再試行
            if (response.statusCode() == 429) {
                long retryAfterMillis = 1000;
                Optional<String> retryAfterHeader = response.headers().firstValue("Retry-After");
                if (retryAfterHeader.isPresent()) {
                    try {
                        retryAfterMillis = (long) (Double.parseDouble(retryAfterHeader.get()) * 1000);
                    } catch (NumberFormatException ignored) {}
                }
                Thread.sleep(Math.max(500, retryAfterMillis));
                client.send(request, HttpResponse.BodyHandlers.discarding());
            }

            // メッセージ間のタイムスタンプ順序を Discord UI 上でも確実に保つため、送信ごとに微小待機 (300ms)
            Thread.sleep(300);
        } catch (Exception e) {
            logger.warn("Discord Webhook transmission failed: {}", e.getMessage());
        }
    }
}
