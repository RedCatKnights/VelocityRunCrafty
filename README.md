# VelocityRunCrafty

**VelocityRunCrafty** is a Velocity proxy plugin that integrates **Velocity** with **Crafty Controller** to **automatically start stopped backend servers when a player connects to the proxy**.

You can keep your backend servers stopped to save system resources while idle, and automatically spin them up on demand as soon as a player attempts to join.

---
> ⚠️ **[Important Notice]**
> This code was created and tested for my own personal environment. Regarding future updates, bug reports, and fix requests, I may or may not address them when I feel like it (essentially unmaintained). If you happen to have any bug reports or questions, feel free to open a GitHub Issue—though I can only promise to look into them when I feel like it. This is released "as-is" primarily as a personal "memo / backup" or for anyone looking for a similar lightweight solution, so please keep that in mind before using.
---
## 🤖 Note on Development
The code for this plugin was created with the support of AI (Gemini). While I have basic programming knowledge, writing code completely from scratch is difficult, so I am very grateful for the AI's assistance.

---

## Key Features

* **On-Demand Auto-Start**
  When a player connects to the Velocity proxy and one or more monitored backend servers are offline, the plugin displays a waiting message, temporarily disconnects (kicks) the player, and begins the startup sequence in the background. If all servers are already running, the player logs in normally without interruption.

* **Sequential Startup & Post-Check Restart**
  Checks each server listed in `config.yml` in order, sending a start request only to offline servers and polling until they are up. Once the initial sequence finishes, it performs a secondary check across all servers and triggers a follow-up start request if any server went offline during the process.

* **Multi-Crafty Controller Support**
  Register multiple Crafty Controller instances and assign each backend server to its respective controller. Includes a per-controller `verify_tls` option to support self-signed certificates or internal IP environments.

* **Discord Webhook Notifications**
  Send notifications to Discord for process start, skipped (already running) servers, individual server startups, final results (all started / partial success / all failed), and detailed error logs. Includes a configurable cooldown to prevent spam and a "silent players" list to suppress notifications when specific users connect.

* **Maintenance Plugin Integration (Optional)**
  If the `Maintenance` plugin for Velocity is installed and maintenance mode is active, player kicks and automatic server startups are automatically skipped.

* **Full Message Customization**
  Customize all player kick messages, Discord Webhook templates, and console log outputs via `language.yml`.

## How It Works

1. **Player Connects to Velocity**
2. **Status Check**
   * If `Maintenance` mode is active: Does nothing and allows normal handling.
   * If all registered servers are already running: Allows the player to join without disconnecting.
3. **Player Notification & Startup Trigger**
   * If any registered server is offline, the player is disconnected with a customizable message (e.g., *"Starting the server..."*).
   * An asynchronous startup sequence begins in the background (thread-safe locking prevents duplicate tasks even if multiple players connect simultaneously).
4. **Sequential Startup & Monitoring**
   * Iterates through the servers defined in `config.yml` and sends start requests via the Crafty Controller API for stopped servers.
   * Polls server status according to the configured delay, interval, and retry limits, followed by a final re-check across all servers.
5. **Reconnect & Play**
   * Once the servers are up (and notified via Discord if enabled), players can reconnect and enter the game.

## Requirements

* **Proxy Server**: Velocity 3.3.0 or newer
* **Java**: Java 17 or newer
* **Server Panel**: Crafty Controller (API v2 with a valid API key)
* **Optional Integration**: Maintenance plugin (to prevent auto-starts during maintenance)

## Installation

1. Place `VelocityRunCrafty-3.0.jar` into your Velocity server's `plugins` directory.
2. Start Velocity once to generate the default configuration files in `plugins/velocityruncrafty/`:
   * `config.yml` (Crafty Controller endpoints, target servers, timing settings, Discord Webhook settings)
   * `language.yml` (Kick message, Discord notification templates, console log messages)
3. Edit `config.yml` and `language.yml` to match your environment, then restart Velocity.

## Configuration Guide (`config.yml`)

### 1. Crafty Controller Instances (`crafty_controllers`)

Define the URL and API key for one or more Crafty Controller instances.

```yaml
crafty_controllers:
  default:
    url: "http://crafty-controller:8443"
    api_key: "my_api_key"
    # Set to false if using self-signed certificates or internal IPs; true for valid SSL certificates
    verify_tls: false
  secondary:
    url: "https://crafty-node2:8443"
    api_key: "second_api_key"
    verify_tls: true
```

### 2. Startup Sequence Timing (`settings`)

```yaml
settings:
  # Initial wait time (in seconds) after sending a start request before polling
  start-delay-seconds: 5
  # Polling interval (in seconds) to check if the server is running
  check-interval-seconds: 10
  # Maximum number of polling retries (e.g., 10s * 5 retries = up to 50s wait)
  max-retries: 5
```

### 3. Monitored Backend Servers (`servers`)

Define the backend servers to monitor and auto-start.

```yaml
servers:
  "メイン鯖":
    crafty: "default"      # Controller identifier defined under crafty_controllers
    server_id: "ID_A"      # Server UUID/ID in Crafty Controller
    notify_discord: true   # Whether to send a Discord notification when this server starts
  "サブ鯖":
    crafty: "default"
    server_id: "ID_B"
    notify_discord: true
  "開発鯖":
    crafty: "secondary"
    server_id: "ID_C"
    notify_discord: false
```

### 4. Discord Webhook Notifications (`discord`)

```yaml
discord:
  enabled: false
  webhook_url: "https://discord.com/api/webhooks/..."

  # Cooldown (in seconds) to prevent Webhook spam from rapid reconnections
  cooldown_seconds: 60

  # Listed players (case-insensitive) will trigger server startup without sending any Discord notifications
  silent_players:
    - "Owner"
    - "AdminUser"

  # Toggle notifications per event type
  notifications:
    process_started: true   # When the startup sequence begins
    server_skipped: true    # When an already-running server is skipped
    server_started: true    # When an individual server finishes starting
    final_result: true      # Overall summary (all-started / partial-success / all-failed)

  # Detailed error logging on startup failure or timeout
  detailed_error:
    console: true           # Output detailed errors to the Velocity console
    discord: false          # Send detailed errors to Discord
```

## Message Customization (`language.yml`)

Edit `language.yml` to customize all user-facing and log text:

* **`messages.starting`**: Disconnect message shown to players while servers are starting (supports `&` legacy color codes and `%player%`).
* **`discord-payload`**: Templates for Discord Webhook messages (supports placeholders such as `%player%`, `%server_name%`, `%success%`, `%attempted%`, etc.).
* **`console-logs`**: Log messages printed to the Velocity console.

## Regarding the Automatic Server Shutdown Function...

This plugin, VelocityRunCrafty, does not have a function to automatically shut down the server...

To automatically shut down the server, please install a third-party plugin on your server.

Third-party plugin: [AutoShutdown](https://github.com/RedCatKnights/AutoShutdown)

## Development Note

AI (Gemini) assisted in writing the code for this plugin. While I have some basic programming knowledge, coding this from scratch would have been difficult, so I am grateful for the AI's help.

## License / Credits

* **Author**: RedCat
* **Version**: 3.0

### config.yml (en_us)

```yaml
# ==============================================================================
# VelocityRunCrafty Configuration File (v3.0)
# ==============================================================================

# Definitions for multiple Crafty Controller instances
# Supports future server expansion and distributed setups by allowing multiple controllers.
# Format: instance_id: { url, api_key, verify_tls }
crafty_controllers:
  default:
    url: "http://crafty-controller:8443"
    api_key: "my_api_key"
    # Whether to verify TLS certificates (recommended to set to false when using self-signed certificates or internal IPs)
    verify_tls: false
  secondary:
    url: "https://crafty-node2:8443"
    api_key: "second_api_key"
    verify_tls: true

# Startup sequence settings
settings:
  # Initial wait time (in seconds) after sending a start request
  start-delay-seconds: 5
  # Polling interval (in seconds) for checking startup status
  check-interval-seconds: 10
  # Maximum number of startup status checks
  # Example: check-interval-seconds: 10 * max-retries: 5 waits up to 50 seconds
  max-retries: 5

# List of backend servers to monitor and start
# crafty: Identifier of the target Crafty Controller (defined under crafty_controllers)
# server_id: Server UUID/ID in Crafty Controller
# notify_discord: Whether to send a Discord notification when this server finishes starting (true/false)
servers:
  "メイン鯖":
    crafty: "default"
    server_id: "ID_A"
    notify_discord: true
  "サブ鯖":
    crafty: "default"
    server_id: "ID_B"
    notify_discord: true
  "開発鯖":
    crafty: "secondary"
    server_id: "ID_C"
    notify_discord: false

# Discord Webhook notification settings
discord:
  # Global enable/disable switch for Webhook notifications
  # Set to true when using notifications and configure webhook_url.
  enabled: false
  webhook_url: "https://discord.com/api/webhooks/..."

  # Notification cooldown time (in seconds): suppresses repeated Webhook posts on rapid connections
  cooldown_seconds: 60

  # List of silent-start player MCIDs (case-insensitive)
  # When these players connect, they are kicked as usual, but no Discord notifications are sent.
  silent_players:
    - "Owner"
    - "AdminUser"

  # Toggle notifications per event timing
  notifications:
    # Notification when the startup process begins
    process_started: true
    # Notification when a running server is skipped
    server_skipped: true
    # Notification when each server finishes starting
    server_started: true
    # Final result notification when the process completes (all-started / partial-success / all-failed)
    final_result: true

  # Detailed error log output settings on startup failure or timeout
  detailed_error:
    # Output detailed logs to console (true/false)
    console: true
    # Send error details to Discord notifications (true/false)
    discord: false
```

### language.yml (en_us)

```yaml
# ==============================================================================
# VelocityRunCrafty Language & Message Configuration File
# All player-facing messages, Discord notification texts, and log messages are managed here.
# Messages are not hardcoded inside the Java code.
# ==============================================================================

# In-game player messages
messages:
  # Disconnect message shown to players when a server is starting and unavailable to join
  starting: "&e[AutoStart] &7Starting the server. Please wait until it is ready..."

# Discord Webhook message templates
discord-payload:
  # When the startup process starts (%player%: connecting player name)
  process-started: "🚀 **Server startup process started** (Triggered by: `%player%`)"
  # When a running server is skipped (%server_name%: server name)
  server-skipped: "⏭️ Skipped server **%server_name%** because it is already running."
  # When an individual server finishes starting (%server_name%: server name)
  server-started: "✅ Server **%server_name%** has started."
  # Notification when all servers have started
  all-started: "🎉 All servers have started! You can join now."
  # Notification when only some servers could be started (%success%: succeeded count, %attempted%: attempted count)
  partial-success: "⚠️ Server startup finished, but some servers could not be confirmed running (%success%/%attempted%)."
  # Notification when all servers failed to start
  all-failed: "❌ Failed to start all servers."
  # Detailed error information on startup failure or timeout (%server_name%, %crafty_id%, %reason%)
  error-detail: "⚠️ **Startup Error Details** [%server_name% / Crafty: %crafty_id%]: %reason%"

# Console log output message templates
console-logs:
  plugin-enabled: "[AutoStart] Plugin enabled (v%version%)"
  maintenance-active: "[AutoStart] Skipped server startup and kick handling because maintenance mode is active."
  silent-player-login: "[AutoStart] Detected silent player (%player%) login. Running startup task with Discord notifications suppressed."
  cooldown-active: "[AutoStart] Skipped Discord notification because it is within %cooldown% seconds of the last notification."
  checking-server: "[AutoStart] Checking status of server [%server_name%] (ID: %server_id%, Crafty: %crafty_id%)..."
  server-already-running: "[AutoStart] Skipping server [%server_name%] because it is already running."
  server-starting: "[AutoStart] Sent start request to server [%server_name%]."
  server-started-success: "[AutoStart] Confirmed server [%server_name%] has started."
  server-start-timeout: "[AutoStart] Timed out waiting for server [%server_name%] to start (max retries: %max_retries%)."
  post-check-start: "[AutoStart] Starting post-completion full re-check."
  post-check-restart: "[AutoStart] Sent follow-up start request because server [%server_name%] was offline."
  error-crafty-request: "[AutoStart] Crafty API request failed [%crafty_id% / %server_name%]: %reason%"
  error-crafty-status: "[AutoStart] Crafty API status error [%crafty_id% / %server_name%]: HTTP %status_code% (%reason%)"
```
