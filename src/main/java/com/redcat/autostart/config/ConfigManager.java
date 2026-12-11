package com.redcat.autostart.config;

import org.yaml.snakeyaml.Yaml;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * 設定ファイル (config.yml) および言語ファイル (language.yml) の読み込みと管理を行うクラス。
 * 複数 Crafty Controller 設定のパース、サーバーごとの通知設定、プレースホルダー置換付きメッセージ取得、
 * およびサイレントプレイヤー判定を提供します。
 */
public class ConfigManager {
    private Map<String, Object> config;
    private Map<String, Object> lang;

    private final Map<String, CraftyControllerConfig> craftyControllers = new LinkedHashMap<>();
    private final Map<String, ServerTargetConfig> targetServers = new LinkedHashMap<>();
    private final List<String> silentPlayers = new ArrayList<>();

    public ConfigManager(Path dataDirectory) throws IOException {
        if (!Files.exists(dataDirectory)) {
            Files.createDirectories(dataDirectory);
        }
        copyResourceIfAbsent(dataDirectory, "config.yml");
        copyResourceIfAbsent(dataDirectory, "language.yml");

        loadConfigurations(dataDirectory);
        parseSettings();
    }

    /**
     * プラグインの Jar 内からデフォルトの設定ファイルをデータディレクトリにコピーします。
     */
    private void copyResourceIfAbsent(Path data, String file) throws IOException {
        Path target = data.resolve(file);
        if (!Files.exists(target)) {
            try (InputStream in = getClass().getClassLoader().getResourceAsStream(file)) {
                if (in != null) {
                    Files.copy(in, target);
                }
            }
        }
    }

    /**
     * YAML ファイルのパースを行い、内部マップに格納します。
     */
    private void loadConfigurations(Path dataDirectory) throws IOException {
        Yaml yaml = new Yaml();
        try (InputStream c = Files.newInputStream(dataDirectory.resolve("config.yml"));
             InputStream l = Files.newInputStream(dataDirectory.resolve("language.yml"))) {
            this.config = yaml.load(c);
            this.lang = yaml.load(l);
        }
        if (this.config == null) this.config = new HashMap<>();
        if (this.lang == null) this.lang = new HashMap<>();
    }

    /**
     * 設定内容を解析し、型安全なデータ構造へ変換します。
     */
    @SuppressWarnings("unchecked")
    private void parseSettings() {
        // 1. Crafty Controller 設定の解析
        craftyControllers.clear();
        Object controllersObj = config.get("crafty_controllers");
        if (controllersObj instanceof Map) {
            Map<String, Object> controllersMap = (Map<String, Object>) controllersObj;
            for (Map.Entry<String, Object> entry : controllersMap.entrySet()) {
                if (entry.getValue() instanceof Map) {
                    Map<String, Object> cCfg = (Map<String, Object>) entry.getValue();
                    String url = (String) cCfg.getOrDefault("url", "");
                    String apiKey = (String) cCfg.getOrDefault("api_key", "");
                    boolean verifyTls = Boolean.parseBoolean(String.valueOf(cCfg.getOrDefault("verify_tls", "false")));
                    craftyControllers.put(entry.getKey(), new CraftyControllerConfig(entry.getKey(), url, apiKey, verifyTls));
                }
            }
        }

        // 後方互換性対応: 旧形式の "crafty" セクションが存在する場合は "default" として登録
        if (craftyControllers.isEmpty() && config.get("crafty") instanceof Map) {
            Map<String, Object> oldCrafty = (Map<String, Object>) config.get("crafty");
            String url = (String) oldCrafty.getOrDefault("url", "");
            String apiKey = (String) oldCrafty.getOrDefault("api_key", "");
            boolean verifyTls = Boolean.parseBoolean(String.valueOf(oldCrafty.getOrDefault("verify_tls", "false")));
            craftyControllers.put("default", new CraftyControllerConfig("default", url, apiKey, verifyTls));
        }

        // 2. 監視対象サーバー設定の解析
        targetServers.clear();
        Object serversObj = config.get("servers");
        if (serversObj instanceof Map) {
            Map<String, Object> serversMap = (Map<String, Object>) serversObj;
            for (Map.Entry<String, Object> entry : serversMap.entrySet()) {
                String serverName = entry.getKey();
                if (entry.getValue() instanceof Map) {
                    Map<String, Object> sCfg = (Map<String, Object>) entry.getValue();
                    String serverId = String.valueOf(sCfg.getOrDefault("server_id", ""));
                    String craftyId = String.valueOf(sCfg.getOrDefault("crafty", "default"));
                    boolean notifyDiscord = Boolean.parseBoolean(String.valueOf(sCfg.getOrDefault("notify_discord", "true")));
                    targetServers.put(serverName, new ServerTargetConfig(serverName, serverId, craftyId, notifyDiscord));
                } else if (entry.getValue() != null) {
                    // 旧形式: サーバー名: "サーバーID" のシンプルな文字列マッピングの場合
                    String serverId = String.valueOf(entry.getValue());
                    targetServers.put(serverName, new ServerTargetConfig(serverName, serverId, "default", true));
                }
            }
        }

        // 3. サイレントプレイヤー一覧の解析
        silentPlayers.clear();
        Map<String, Object> discordCfg = getMap(config, "discord");
        Object silentObj = discordCfg.get("silent_players");
        if (silentObj instanceof List) {
            for (Object p : (List<?>) silentObj) {
                if (p != null) {
                    silentPlayers.add(p.toString().trim());
                }
            }
        }
    }

    public Map<String, CraftyControllerConfig> getCraftyControllers() {
        return craftyControllers;
    }

    public Map<String, ServerTargetConfig> getTargetServers() {
        return targetServers;
    }

    // 起動タイミング設定
    public int getStartDelaySeconds() {
        return getInt(getMap(config, "settings"), "start-delay-seconds", 5);
    }

    public int getCheckIntervalSeconds() {
        return getInt(getMap(config, "settings"), "check-interval-seconds", 10);
    }

    public int getMaxRetries() {
        return getInt(getMap(config, "settings"), "max-retries", 5);
    }

    // Discord設定
    public boolean isDiscordEnabled() {
        return getBoolean(getMap(config, "discord"), "enabled", false);
    }

    public String getDiscordWebhookUrl() {
        return getString(getMap(config, "discord"), "webhook_url", "");
    }

    public int getDiscordCooldownSeconds() {
        return getInt(getMap(config, "discord"), "cooldown_seconds", 0);
    }

    public boolean isNotificationProcessStarted() {
        Map<String, Object> notif = getMap(getMap(config, "discord"), "notifications");
        return getBoolean(notif, "process_started", true);
    }

    public boolean isNotificationServerSkipped() {
        Map<String, Object> notif = getMap(getMap(config, "discord"), "notifications");
        return getBoolean(notif, "server_skipped", true);
    }

    public boolean isNotificationServerStarted() {
        Map<String, Object> notif = getMap(getMap(config, "discord"), "notifications");
        return getBoolean(notif, "server_started", true);
    }

    public boolean isNotificationFinalResult() {
        Map<String, Object> notif = getMap(getMap(config, "discord"), "notifications");
        return getBoolean(notif, "final_result", true);
    }

    public boolean isDetailedErrorConsole() {
        Map<String, Object> detail = getMap(getMap(config, "discord"), "detailed_error");
        return getBoolean(detail, "console", true);
    }

    public boolean isDetailedErrorDiscord() {
        Map<String, Object> detail = getMap(getMap(config, "discord"), "detailed_error");
        return getBoolean(detail, "discord", false);
    }

    /**
     * 指定されたプレイヤー名がサイレント起動対象かを大文字小文字を区別せず判定します。
     */
    public boolean isSilentPlayer(String playerName) {
        if (playerName == null) return false;
        return silentPlayers.stream().anyMatch(p -> p.equalsIgnoreCase(playerName));
    }

    // メッセージおよびログ取得（プレースホルダー置換対応）
    public String getMessage(String path, Map<String, String> placeholders) {
        return resolveTemplate(getMap(lang, "messages"), path, placeholders);
    }

    public String getDiscordPayload(String path, Map<String, String> placeholders) {
        return resolveTemplate(getMap(lang, "discord-payload"), path, placeholders);
    }

    public String getConsoleLog(String path, Map<String, String> placeholders) {
        return resolveTemplate(getMap(lang, "console-logs"), path, placeholders);
    }

    private String resolveTemplate(Map<String, Object> section, String key, Map<String, String> placeholders) {
        Object val = section.get(key);
        if (val == null) {
            return key;
        }
        String text = String.valueOf(val);
        if (placeholders != null && !placeholders.isEmpty()) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                text = text.replace(entry.getKey(), entry.getValue() != null ? entry.getValue() : "");
            }
        }
        return text;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> getMap(Map<String, Object> parent, String key) {
        if (parent == null) return Collections.emptyMap();
        Object obj = parent.get(key);
        return (obj instanceof Map) ? (Map<String, Object>) obj : Collections.emptyMap();
    }

    private String getString(Map<String, Object> map, String key, String def) {
        Object val = map.get(key);
        return (val != null) ? String.valueOf(val) : def;
    }

    private int getInt(Map<String, Object> map, String key, int def) {
        Object val = map.get(key);
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        if (val != null) {
            try { return Integer.parseInt(String.valueOf(val)); } catch (NumberFormatException ignored) {}
        }
        return def;
    }

    private boolean getBoolean(Map<String, Object> map, String key, boolean def) {
        Object val = map.get(key);
        if (val != null) {
            return Boolean.parseBoolean(String.valueOf(val));
        }
        return def;
    }
}
