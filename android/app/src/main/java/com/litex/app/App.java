package com.litex.app;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // 后台异步裁剪超限的流媒体临时缓存,保留核心 JS 秒开包、V8 编译缓存与登录态
        FastNetwork.POOL.execute(() -> CacheCleaner.smartTrim(this));
        // 进程一启动即并发预热 DNS 与 TLS 连接池,消除首屏握手等待
        FastNetwork.prewarm();
    }
}
