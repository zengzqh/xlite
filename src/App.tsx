import { useState } from "react";

const MASTER = "adminzqh";

type Screen = "unlock" | "set" | "app";

function LockDemo() {
  const [screen, setScreen] = useState<Screen>("set");
  const [pwds, setPwds] = useState<string[]>([]); // 最多 2 个:当前 + 旧
  const [input, setInput] = useState("");
  const [p1, setP1] = useState("");
  const [p2, setP2] = useState("");
  const [keep, setKeep] = useState(true);
  const [err, setErr] = useState("");

  const hasOld = pwds.length > 0;

  const unlock = () => {
    if (!input) return;
    if (input === MASTER) {
      setInput("");
      setErr("");
      setScreen("set");
    } else if (pwds.includes(input)) {
      setInput("");
      setErr("");
      setScreen("app");
    } else {
      setErr("密码错误,请重试");
      setInput("");
    }
  };

  const save = () => {
    if (p1.length < 4) return setErr("密码至少需要 4 位");
    if (p1 !== p2) return setErr("两次输入不一致");
    if (p1 === MASTER) return setErr("不能使用通用密码作为新密码");
    setPwds(hasOld && keep ? [p1, pwds[0]] : [p1]);
    setP1("");
    setP2("");
    setErr("");
    setScreen("app");
  };

  const field =
    "w-full h-12 rounded-2xl bg-[#16181c] border border-[#2f3336] px-4 text-white placeholder-[#71767b] outline-none focus:border-[#1d9bf0]";
  const primary =
    "w-full h-12 rounded-full bg-[#1d9bf0] text-white font-bold active:scale-[0.98] transition";

  return (
    <div className="mx-auto w-[300px] rounded-[2.5rem] border-[6px] border-[#2f3336] bg-black shadow-2xl shadow-sky-500/10 overflow-hidden">
      <div className="h-[560px] flex flex-col">
        {screen === "app" ? (
          <>
            <div className="h-12 px-4 flex items-center justify-between border-b border-[#2f3336]">
              <div className="font-bold text-white">
                Lite <span className="text-[#1d9bf0]">X</span>
              </div>
              <div className="flex gap-4 text-[#e7e9ea] text-lg">
                <span>↻</span>
                <span>⋮</span>
              </div>
            </div>
            <div className="h-0.5 bg-[#1d9bf0] w-full" />
            <div className="flex-1 overflow-hidden px-4 py-3 space-y-4">
              {[
                ["小明", "@xiaoming", "今天的天空很好看 ☁️"],
                ["代码猫", "@codecat", "轻量才是真正的自由。"],
                ["Lite X", "@litex", "登录一次,Cookie 会保留,缓存每次启动自动清理。"],
              ].map(([n, h, t]) => (
                <div key={h} className="flex gap-3">
                  <div className="w-9 h-9 rounded-full bg-gradient-to-br from-sky-400 to-indigo-500 shrink-0" />
                  <div>
                    <div className="text-sm text-white font-semibold">
                      {n} <span className="text-[#71767b] font-normal">{h}</span>
                    </div>
                    <div className="text-sm text-[#e7e9ea]">{t}</div>
                  </div>
                </div>
              ))}
            </div>
            <div className="p-4">
              <button
                className="w-full h-11 rounded-full border border-[#2f3336] text-[#e7e9ea] text-sm"
                onClick={() => {
                  setScreen("unlock");
                }}
              >
                锁定应用
              </button>
            </div>
          </>
        ) : (
          <div className="flex-1 flex flex-col items-center justify-center px-7 text-center">
            <div className="w-20 h-20 rounded-full bg-[#16181c] border-2 border-[#1d9bf0] flex items-center justify-center text-3xl font-bold text-white">
              X
            </div>
            <div className="mt-5 text-2xl font-bold text-white">
              {screen === "unlock" ? "Lite X" : hasOld ? "设置新密码" : "首次使用,请设置密码"}
            </div>
            <div className="mt-2 text-sm text-[#71767b]">
              {screen === "unlock" ? "输入密码以继续" : "至少 4 位字符"}
            </div>

            {screen === "unlock" ? (
              <div className="w-full mt-7 space-y-3">
                <input
                  type="password"
                  className={field}
                  placeholder="密码"
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  onKeyDown={(e) => e.key === "Enter" && unlock()}
                />
                {err && <div className="text-sm text-[#f4212e]">{err}</div>}
                <button className={primary} onClick={unlock}>
                  解锁
                </button>
                <div className="text-xs text-[#71767b] pt-2">
                  忘记密码?输入通用密码可重新设置
                </div>
              </div>
            ) : (
              <div className="w-full mt-6 space-y-3">
                <input
                  type="password"
                  className={field}
                  placeholder="新密码"
                  value={p1}
                  onChange={(e) => setP1(e.target.value)}
                />
                <input
                  type="password"
                  className={field}
                  placeholder="再次输入新密码"
                  value={p2}
                  onChange={(e) => setP2(e.target.value)}
                />
                {hasOld && (
                  <label className="flex items-center gap-2 text-sm text-[#e7e9ea] text-left">
                    <input
                      type="checkbox"
                      checked={keep}
                      onChange={(e) => setKeep(e.target.checked)}
                      className="accent-[#1d9bf0]"
                    />
                    保留旧密码(新旧都可解锁)
                  </label>
                )}
                {err && <div className="text-sm text-[#f4212e]">{err}</div>}
                <button className={primary} onClick={save}>
                  保存并进入
                </button>
                {hasOld && (
                  <button
                    className="w-full h-11 rounded-full border border-[#2f3336] text-[#e7e9ea] text-sm"
                    onClick={() => {
                      setErr("");
                      setScreen("unlock");
                    }}
                  >
                    返回
                  </button>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}

const features = [
  {
    t: "不膨胀",
    d: "每次启动自动清空 HTTP / Code / GPU / ServiceWorker 缓存;退出应用清缓存;缓存超过 60MB 自动清;不下载文件、不自动播放视频、可开无图模式。",
  },
  {
    t: "可登录",
    d: "使用系统 WebView 加载 x.com,伪装为手机 Chrome,账号密码登录可用,Cookie 持久保存,清缓存不掉登录。",
  },
  {
    t: "完整网页内容",
    d: "所有链接在应用内打开,支持发推选图、视频全屏、返回键后退。",
  },
  {
    t: "启动密码",
    d: "密码以 加盐 SHA-256 保存。通用密码 adminzqh 进入改密界面;可选保留旧密码,新旧密码都可解锁。切后台 30 秒自动上锁。",
  },
];

const steps = [
  "把本项目全部文件(含 .github 与 android 文件夹)上传到一个新的 GitHub 仓库的 main 分支。",
  "打开仓库的 Actions 页面,会自动运行 “Build APK”(也可手动点 Run workflow)。",
  "约 3–5 分钟后,进入该次运行的页面,在 Artifacts 里下载 LiteX-apk.zip。",
  "解压得到 app-release.apk,发到手机安装即可(需允许安装未知来源应用)。",
];

export default function App() {
  return (
    <div className="min-h-screen bg-black text-[#e7e9ea]">
      <div className="max-w-5xl mx-auto px-6 py-14">
        <header className="text-center">
          <div className="inline-flex items-center gap-2 rounded-full border border-[#2f3336] px-4 py-1 text-xs text-[#71767b]">
            Android APK · 原生 WebView · 无第三方依赖
          </div>
          <h1 className="mt-5 text-5xl font-extrabold tracking-tight text-white">
            Lite <span className="text-[#1d9bf0]">X</span>
          </h1>
          <p className="mt-4 text-[#71767b] max-w-xl mx-auto">
            轻量版推特客户端:直接读取网页内容、应用内登录、启动先验证密码,并且不会越用越占空间。
          </p>
          <div className="mt-7 flex flex-col items-center gap-3">
            <a
              href="/LiteX.apk"
              download="LiteX.apk"
              className="inline-flex items-center gap-2.5 rounded-full bg-[#1d9bf0] px-7 py-3.5 text-sm font-bold text-white shadow-lg shadow-sky-500/20 hover:bg-[#1a8cd8] active:scale-[0.98] transition"
            >
              <span>⬇</span>
              <span>下载 LiteX.apk（v1.0 · 20.5 KB）</span>
            </a>
            <div className="text-xs text-[#71767b]">
              包名 com.litex.app · Android 7.0+ (API 24–34) · R8 Release 优化 · V2/V3 已签名可直接安装
            </div>
          </div>
        </header>

        <section className="mt-14 grid md:grid-cols-2 gap-10 items-center">
          <div className="grid gap-4">
            {features.map((f) => (
              <div key={f.t} className="rounded-2xl border border-[#2f3336] bg-[#0b0c0e] p-5">
                <div className="font-bold text-white">{f.t}</div>
                <div className="mt-1 text-sm text-[#8b98a5] leading-relaxed">{f.d}</div>
              </div>
            ))}
          </div>
          <div>
            <LockDemo />
            <p className="mt-4 text-center text-xs text-[#71767b]">
              交互演示:先设置密码 → 锁定 → 用密码解锁,或输入 adminzqh 重设
            </p>
          </div>
        </section>

        <section className="mt-16">
          <h2 className="text-2xl font-bold text-white">在 GitHub 上打包成 APK</h2>
          <ol className="mt-5 grid gap-3">
            {steps.map((s, i) => (
              <li key={i} className="flex gap-4 rounded-2xl border border-[#2f3336] bg-[#0b0c0e] p-4">
                <span className="w-7 h-7 shrink-0 rounded-full bg-[#1d9bf0] text-white text-sm font-bold flex items-center justify-center">
                  {i + 1}
                </span>
                <span className="text-sm text-[#e7e9ea] leading-relaxed">{s}</span>
              </li>
            ))}
          </ol>
        </section>

        <section className="mt-16">
          <h2 className="text-2xl font-bold text-white">源码结构</h2>
          <pre className="mt-5 overflow-x-auto rounded-2xl border border-[#2f3336] bg-[#0b0c0e] p-5 text-xs text-[#8b98a5] leading-relaxed">
{`.github/workflows/build-apk.yml      GitHub Actions 打包流程
android/
  settings.gradle · build.gradle
  app/build.gradle
  app/src/main/
    AndroidManifest.xml
    java/com/litex/app/
      LockActivity.java    启动密码 / 设置新密码界面
      MainActivity.java    WebView 主界面、顶栏、菜单
      Security.java        密码哈希、通用密码 adminzqh、自动上锁
      CacheCleaner.java    防存储膨胀
      App.java             启动时瘦身
    res/                   图标、主题`}
          </pre>
          <p className="mt-4 text-xs text-[#71767b]">
            修改通用密码:编辑 Security.java 里的 MASTER;修改自动上锁时间:RELOCK_MS。
          </p>
        </section>
      </div>
    </div>
  );
}
