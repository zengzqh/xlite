package com.litex.app;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // 智能分层瘦身:仅裁剪超限流媒体垃圾,保留核心 JS 加速包与登录态
        CacheCleaner.smartTrimOnStart(this);
        // 进程一启动即在后台异步预热核心节点 DNS,消除首屏等待
        NodeRouter.prewarmNetworkAsync(this);
    }
}
