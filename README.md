# Lite X — 原生极速版轻量 X 客户端

100% 保留原版纯净黑界面与完整 `x.com` 原生体验，不添加任何多余模块或标签栏；仅在底层针对访问速度做了四层深度加速改造，整包仅 **24.5 KB**。

## 底层四重加速机制
1. **锁屏后台预渲染与热实例常驻（`PreloadEngine.java`）**
   - 采用 `MutableContextWrapper` 热复用架构：打开应用停留在密码界面的 1–3 秒内，后台已静默启动内核并提前加载 `https://x.com/home`，开启离屏预光栅化（`OffscreenPreRaster`）与 GPU 硬件加速。
   - 输入密码点击解锁瞬间 **0ms 直接挂载已加载完成的页面**；退出主界面时仅解绑上下文而不销毁热实例，二次进入秒开。
2. **核心不可变静态包本地闪存直出（`TurboAccelerator.java`）**
   - `abs.twimg.com` 核心 `.js` / `.css` / `.woff2` 静态资源首次由 Chromium 原生 HTTP/3 QUIC 流式极速加载并异步落盘，之后每次打开直接 `<1ms` 从本地闪存返回，彻底省去反复下载 8MB 核心脚本的时间。
3. **并发 DNS 预解析 + TLS 预连接池（`FastNetwork.java`）**
   - 进程启动瞬间并发预热 `x.com`、`api.x.com`、`abs.twimg.com`、`pbs.twimg.com`、`video.twimg.com`、`t.co` 的系统 DNS 缓存与 HTTPS Keep-Alive 热连接，省去首屏冷握手延迟。
4. **遥测/广告零延迟阻断 + 智能分层瘦身（`CacheCleaner.java`）**
   - 网络层直接秒返 `204` 阻断 `analytics`、`ads`、`scribe`、`client_event` 等后台拖慢请求，将并发带宽全部留给时间线与图片。
   - 保留 V8 编译缓存与静态秒开包，仅在图片/视频临时缓存超过 60MB 时后台无感清理，登录 Cookie 永久保留。
