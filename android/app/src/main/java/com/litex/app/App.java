package com.litex.app;

import android.app.Application;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        // 进程每次启动先瘦身:清理上次留下的缓存,保留登录状态
        CacheCleaner.trimOnStart(this);
    }
}
