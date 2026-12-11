package com.redcat.autostart.integration;

import com.velocitypowered.api.proxy.ProxyServer;
import java.lang.reflect.Method;

/**
 * Velocity の Maintenance プラグインとの連携を担当するクラス。
 * メンテナンスモードが有効な場合は、サーバー起動シーケンスの発動やプレイヤーのキック処理を抑制します。
 * クラスの直接インポートを行わずリフレクション経由で呼び出すことにより、
 * Maintenance プラグインが導入されていない環境でも NoClassDefFoundError を起こさずに安全に動作します。
 */
public class MaintenanceHook {
    private final ProxyServer proxy;
    private final boolean loaded;

    /**
     * @param proxy Velocity プロキシサーバーインスタンス
     */
    public MaintenanceHook(ProxyServer proxy) {
        this.proxy = proxy;
        // プラグインマネージャーから maintenance プラグインがロードされているかを判定
        this.loaded = proxy.getPluginManager().isLoaded("maintenance");
    }

    /**
     * 現在プロキシ全体でメンテナンスモードが有効になっているかを判定します。
     *
     * @return メンテナンスモードが有効な場合は true、無効または未導入の場合は false
     */
    public boolean isMaintenanceActive() {
        if (!loaded) {
            return false;
        }
        try {
            // eu.kennytv.maintenance.api.MaintenanceProvider.get().isMaintenance() をリフレクションで実行
            Class<?> providerClass = Class.forName("eu.kennytv.maintenance.api.MaintenanceProvider");
            Method getMethod = providerClass.getMethod("get");
            Object apiInstance = getMethod.invoke(null);
            if (apiInstance != null) {
                Method isMaintenanceMethod = apiInstance.getClass().getMethod("isMaintenance");
                Object result = isMaintenanceMethod.invoke(apiInstance);
                if (result instanceof Boolean) {
                    return (Boolean) result;
                }
            }
        } catch (Throwable ignored) {
            // Maintenance プラグインのAPI呼び出しに例外が生じた場合は、安全側に倒して通常稼働 (false) とする
        }
        return false;
    }
}
