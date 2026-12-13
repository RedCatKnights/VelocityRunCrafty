# VelocityRunCrafty

**VelocityRunCrafty** は、Minecraft プロキシサーバー **Velocity** とサーバー管理パネル **Crafty Controller** を連携させ、**プレイヤーの接続をトリガーに停止中のバックエンドサーバーを自動起動する** Velocity プラグインです。

普段はバックエンドサーバーを停止させてリソースを節約しつつ、プレイヤーが接続したタイミングで自動的にサーバーを立ち上げることができます。

---
> ⚠️ **【重要なお知らせ】**
> このコードは私自身の環境（個人用）に合わせて作成・テストしたものです。今後のアップデートや不具合報告・バグ修正への対応については、気が向いたら対応するかもしれません（基本は未定です）。もしバグ報告や質問等があればGitHubのIssueにご連絡いただければと思いますが、対応は気が向いた際になる点をご了承ください。あくまで「メモ・バックアップ」または「同様の機能を探している方向け」の現状渡しとしての公開となりますので、あらかじめご了承ください。
---
## 🤖 開発に関する注記
本プラグインのコード作成にあたっては、AI（Gemini）のサポートを受けています。私自身に簡単なプログラミングの知識はあるものの、ゼロからのコーディングは困難なため、AIの協力に感謝しています。

---

## 主な特徴

* **オンデマンド自動起動**

  プレイヤーが Velocity プロキシへ接続した際、監視対象のバックエンドサーバーが停止していれば、プレイヤーに待機メッセージを表示して一度切断（キック）し、裏側で自動起動処理を開始します。全サーバーがすでに稼働している場合は、そのまま通常通りログインできます。

* **複数サーバーの順次起動＆追い起動**

  `config.yml` に登録したサーバーを上から順にチェックし、停止中のサーバーのみ起動リクエストを送信して起動完了まで監視します。全チェック完了後にも再度状態を確認し、処理中に停止したサーバーがあれば自動で追い起動を行います。

* **複数の Crafty Controller に対応**

  1台の Crafty Controller だけでなく、複数台の Crafty Controller インスタンスを登録し、サーバーごとに接続先を切り替えて管理できます。自己署名証明書環境向けの TLS 証明書検証の有効／無効切り替えにも対応しています。

* **Discord Webhook 通知機能**

  起動プロセスの開始、稼働中サーバーのスキップ、各サーバーの起動完了、最終結果（全起動成功／一部成功／全失敗）、エラー詳細を Discord へ通知できます。通知の連投を防ぐクールダウンや、特定のプレイヤーによる接続時に通知を抑制する「サイレント起動」も設定可能です。

* **Maintenance プラグイン連携（任意）**

  Velocity 用の `Maintenance` プラグインが導入されている場合、メンテナンスモード有効中はプレイヤーのキックおよびサーバーの自動起動を自動的にスキップします。

* **メッセージの完全カスタマイズ**

  プレイヤーに表示する切断メッセージ、Discord 通知の文面、コンソールログまで、すべて `language.yml` から自由に変更できます。

## 動作の流れ

1. **プレイヤーが Velocity に接続**

2. **稼働状態の確認**

   * `Maintenance` プラグインでメンテナンス中の場合：何もせず終了します。

   * 登録されているすべてのサーバーがすでに稼働中の場合：プレイヤーを切断せず、そのままログインを許可します。

3. **プレイヤーへの案内と自動起動の開始**

   * 停止中のサーバーが1台でも存在する場合、プレイヤーに「サーバーを起動しています」といった案内メッセージを表示して一度切断します。

   * バックグラウンドで起動タスクが開始されます（同時に複数人が接続しても起動タスクが重複実行されることはありません）。

4. **順次起動と監視**

   * `config.yml` に設定された各サーバーを順に確認し、停止中であれば Crafty Controller API 経由で起動リクエストを送信します。

   * 設定された待機時間・間隔・試行回数に従って起動完了を確認し、完了後に再度全体の稼働チェックを行います。

5. **再接続してプレイ開始**

   * 起動完了後（Discord 通知を有効にしている場合は完了通知後）、プレイヤーが再度接続するとゲームに参加できます。

## 動作要件

* **プロキシサーバー**: Velocity 3.3.0 以降

* **Java**: Java 17 以降

* **管理パネル**: Crafty Controller（API v2 および API キーが必要）

* **連携プラグイン（任意）**: Maintenance（メンテナンス中の誤起動防止用）

## 導入方法

1. リリースまたはビルドした `VelocityRunCrafty-3.0.jar` を、Velocity サーバーの `plugins` フォルダに配置します。

2. Velocity を一度起動すると、`plugins/velocityruncrafty/` フォルダ内に以下の設定ファイルが自動生成されます。

   * `config.yml`（接続先・監視サーバー・起動待機時間・Discord 通知などの設定）

   * `language.yml`（プレイヤーへの切断メッセージ・Discord 通知文言・ログ文言の設定）

3. `config.yml` と `language.yml` を環境に合わせて編集し、Velocity を再起動して設定を反映します。

## 設定ガイド (`config.yml`)

### 1. Crafty Controller の登録 (`crafty_controllers`)

接続する Crafty Controller の URL と API キーを設定します。複数台の登録が可能です。

```yaml
crafty_controllers:
  default:
    url: "http://crafty-controller:8443"
    api_key: "my_api_key"
    # 自己署名証明書や内部IPを使う場合は false、正規のSSL証明書を使う場合は true
    verify_tls: false
  secondary:
    url: "https://crafty-node2:8443"
    api_key: "second_api_key"
    verify_tls: true
```

### 2. 起動シーケンスのタイミング設定 (`settings`)

```yaml
settings:
  # 起動リクエスト送信後に最初の稼働確認を行うまでの待機時間（秒）
  start-delay-seconds: 5
  # 起動確認のポーリング間隔（秒）
  check-interval-seconds: 10
  # 起動確認の最大試行回数（例: 10秒 × 5回 = 最大50秒待機）
  max-retries: 5
```

### 3. 監視・起動対象サーバーの登録 (`servers`)

自動起動の対象とするサーバーを定義します。

```yaml
servers:
  "メイン鯖":
    crafty: "default"      # crafty_controllers で定義した識別子
    server_id: "ID_A"      # Crafty Controller 上のサーバーUUID/ID
    notify_discord: true   # このサーバーの起動完了を Discord に通知するか
  "サブ鯖":
    crafty: "default"
    server_id: "ID_B"
    notify_discord: true
  "開発鯖":
    crafty: "secondary"
    server_id: "ID_C"
    notify_discord: false
```

### 4. Discord Webhook 通知設定 (`discord`)

```yaml
discord:
  enabled: false
  webhook_url: "https://discord.com/api/webhooks/..."

  # 連続接続時に通知が連投されるのを防ぐクールダウン時間（秒）
  cooldown_seconds: 60

  # 記載したプレイヤーが接続した際は、起動処理は行いつつ Discord 通知を一切送信しません
  silent_players:
    - "Owner"
    - "AdminUser"

  # 通知タイミングごとの ON / OFF
  notifications:
    process_started: true   # 起動プロセス開始時
    server_skipped: true    # すでに起動中のサーバーをスキップした時
    server_started: true    # 個別サーバーの起動完了時
    final_result: true      # 全体の最終結果（全起動完了／一部成功／全失敗）

  # エラー・タイムアウト発生時の詳細出力設定
  detailed_error:
    console: true           # Velocity コンソールに詳細エラーを出力するか
    discord: false          # Discord に詳細エラーを送信するか
```

## メッセージのカスタマイズ (`language.yml`)

`language.yml` を編集することで、ゲーム内や Discord に表示される文章を自由に調整できます。

* **`messages.starting`**: サーバー起動中にプレイヤーを切断する際の画面メッセージ（`&e` などのカラーコードと `%player%` プレースホルダーに対応）

* **`discord-payload`**: Discord に送信される各種通知テンプレート（`%player%`、`%server_name%`、`%success%`、`%attempted%` などのプレースホルダーに対応）

* **`console-logs`**: Velocity のコンソールに出力されるログメッセージ

## サーバーの自動停止機能について...

このプラグインVelocityRunCraftyにはサーバーを自動停止させる機能はありません...

サーバーを自動停止させるにはサードパーティーのプラグインをサーバーに導入してください。

サードパーティープラグイン [AutoShutdown](https://github.com/RedCatKnights/AutoShutdown)

## 開発に関する注記

本プラグインのコード作成にあたっては、AI（Gemini）のサポートを受けています。私自身に簡単なプログラミングの知識はあるものの、ゼロからのコーディングは困難なため、AIの協力に感謝しています。

## ライセンス / クレジット

* **Author**: RedCat

* **Version**: 3.0
* **Version**: 3.0

### config.yml (ja_jp)

```yaml
# ==============================================================================
# VelocityRunCrafty 設定ファイル (v3.0)
# ==============================================================================

# 複数Crafty Controllerインスタンスの定義
# 将来的なサーバー増設や分散運用に対応し、複数のControllerを登録可能です。
# 形式: インスタンス識別子: { url, api_key, verify_tls }
crafty_controllers:
  default:
    url: "http://crafty-controller:8443"
    api_key: "my_api_key"
    # TLS証明書検証を行うかどうか（自己署名証明書や内部IPを利用している場合は false を推奨）
    verify_tls: false
  secondary:
    url: "https://crafty-node2:8443"
    api_key: "second_api_key"
    verify_tls: true

# 起動シーケンスの設定
settings:
  # 起動リクエスト送信後の初期待機時間（秒）
  start-delay-seconds: 5
  # 起動確認のポーリング間隔（秒）
  check-interval-seconds: 10
  # 起動確認の最大試行回数
  # 例: check-interval-seconds: 10 × max-retries: 5 で最大50秒待機
  max-retries: 5

# 監視・起動対象のバックエンドサーバーリスト
# crafty: 接続先Crafty Controllerの識別子（crafty_controllersで定義したもの）
# server_id: Crafty Controller上のサーバーUUID/ID
# notify_discord: このサーバーの起動完了時にDiscord通知を行うか (true/false)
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

# Discord Webhook通知の設定
discord:
  # Webhook通知全体の有効/無効
  # 使用する際は true に変更し、webhook_url を設定してください。
  enabled: false
  webhook_url: "https://discord.com/api/webhooks/..."

  # 通知クールダウン時間（秒）：連続接続時のWebhook連投を抑制
  cooldown_seconds: 60

  # サイレント起動対象のプレイヤーMCID一覧（大文字小文字不問）
  # これらのプレイヤーが接続した際は通常通りキックされますが、Discord通知は一切送信されません。
  silent_players:
    - "Owner"
    - "AdminUser"

  # 通知タイミングごとのON/OFF切り替え
  notifications:
    # 起動プロセス開始時の通知
    process_started: true
    # 起動中サーバーのスキップ通知
    server_skipped: true
    # 各サーバーの起動完了通知
    server_started: true
    # 全体終了時の最終結果通知 (all-started / partial-success / all-failed)
    final_result: true

  # 起動失敗・タイムアウト時の詳細エラーログ出力設定
  detailed_error:
    # コンソールへの詳細ログ出力 (true/false)
    console: true
    # Discord通知へのエラー詳細送信 (true/false)
    discord: false
```

### language.yml (ja_jp)

```yaml
# ==============================================================================
# VelocityRunCrafty 言語・メッセージ設定ファイル
# すべてのプレイヤー向けメッセージ・Discord通知文言・ログ文言はここで管理されます。
# Javaコード内でのハードコードは行われていません。
# ==============================================================================

# ゲーム内プレイヤー向けメッセージ
messages:
  # サーバーが起動中で接続不可の際にプレイヤーに表示する切断メッセージ
  starting: "&e[AutoStart] &7サーバーを起動しています。準備ができるまでしばらくお待ちください..."

# Discord Webhook用メッセージテンプレート
discord-payload:
  # 起動プロセス開始時 (%player%: 接続プレイヤー名)
  process-started: "🚀 **サーバー起動プロセスを開始しました** (接続検知: `%player%`)"
  # 起動中サーバーのスキップ時 (%server_name%: サーバー名)
  server-skipped: "⏭️ サーバー **%server_name%** はすでに起動中のためスキップしました。"
  # 個別サーバー起動完了時 (%server_name%: サーバー名)
  server-started: "✅ サーバー **%server_name%** が起動しました。"
  # すべてのサーバーが起動した時の通知
  all-started: "🎉 すべてのサーバーを起動しました！いつでも参加できます。"
  # 一部のサーバーのみ起動できた時の通知 (%success%: 成功数, %attempted%: 試行数)
  partial-success: "⚠️ サーバーの起動処理が完了しましたが、一部のサーバーの起動を確認できませんでした (%success%/%attempted%)。"
  # すべてのサーバー起動に失敗した時の通知
  all-failed: "❌ すべてのサーバーの起動に失敗しました。"
  # 起動失敗・タイムアウト時の詳細エラー情報 (%server_name%, %crafty_id%, %reason%)
  error-detail: "⚠️ **起動エラー詳細** [%server_name% / Crafty: %crafty_id%]: %reason%"

# コンソール出力ログ用メッセージテンプレート
console-logs:
  plugin-enabled: "[AutoStart] プラグインが有効化されました (v%version%)"
  maintenance-active: "[AutoStart] メンテナンスモードが有効なため、サーバー起動およびキック処理をスキップしました。"
  silent-player-login: "[AutoStart] サイレント対象プレイヤー (%player%) の接続を検知しました。Discord通知を抑制して起動タスクを実行します。"
  cooldown-active: "[AutoStart] 前回通知から %cooldown% 秒以内のため、Discord通知をスキップしました。"
  checking-server: "[AutoStart] サーバー [%server_name%] (ID: %server_id%, Crafty: %crafty_id%) の稼働状態を確認中..."
  server-already-running: "[AutoStart] サーバー [%server_name%] は既に稼働中のためスキップします。"
  server-starting: "[AutoStart] サーバー [%server_name%] へ起動リクエストを送信しました。"
  server-started-success: "[AutoStart] サーバー [%server_name%] の起動を確認しました。"
  server-start-timeout: "[AutoStart] サーバー [%server_name%] の起動確認がタイムアウトしました (最大試行回数: %max_retries%)。"
  post-check-start: "[AutoStart] 全タスク完了後の全体再チェックを開始します。"
  post-check-restart: "[AutoStart] サーバー [%server_name%] がオフラインになっていたため、追い起動リクエストを送信しました。"
  error-crafty-request: "[AutoStart] Crafty APIリクエスト失敗 [%crafty_id% / %server_name%]: %reason%"
  error-crafty-status: "[AutoStart] Crafty APIステータスエラー [%crafty_id% / %server_name%]: HTTP %status_code% (%reason%)"
```
