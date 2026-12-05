import { useState } from "react";

const MASTER = "adminzqh";

type Screen = "unlock" | "set" | "app";

function LockDemo() {
  const [screen, setScreen] = useState<Screen>("set");
  const [pwds, setPwds] = useState<string[]>([]);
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
                ["Lite X", "@litex", "锁屏输密码期间后台已静默预加载 x.com，解锁瞬间 0ms 呈现原生时间线。"],
                ["极速缓存", "@turbo", "abs.twimg.com 核心 JS/CSS 本地闪存 <1ms 直出，不再每次重下 8MB 脚本。"],
                ["纯净拦截", "@clean", "100% 保留 X 原生界面，底层零延迟阻断遥测埋点与广告慢请求。"],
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
                onClick={() => setScreen("unlock")}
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
    t: "锁屏后台预渲染（0ms 解锁秒开）",
    d: "基于 MutableContextWrapper 热复用架构：停留在密码界面输入密码的 1–3 秒内，后台已提前启动内核并加载好 x.com/home，解锁瞬间直接呈现，退出应用也不销毁热实例。",
  },
  {
    t: "核心静态包本地闪存直出",
    d: "修复旧版每次启动清空全部 JS/CodeCache 导致反复重下 8MB 脚本的慢点：独立持久化缓存 abs.twimg.com 核心 JS/CSS/字体（二次命中 <1ms），流媒体图片缓存超 60MB 自动清理，既快又不膨胀。",
  },
  {
    t: "并发 DNS/TLS 预连接 + 遥测阻断",
    d: "进程启动即并发预热 x.com / api.x.com / twimg.com 的 DNS 与 TLS 连接池，并在网络层直接阻断广告与埋点慢请求（秒返 204），把全部并发带宽留给原生时间线与图片。",
  },
  {
    t: "100% 原生纯粹界面",
    d: "不加任何多余标签栏或杂项模块，完整保留 X 原生深色网页体验、账号登录、发推选图、视频全屏与加盐 SHA-256 密码锁（通用密码 adminzqh）。",
  },
];

export default function App() {
  return (
    <div className="min-h-screen bg-black text-[#e7e9ea]">
      <div className="max-w-5xl mx-auto px-6 py-14">
        <header className="text-center">
          <div className="inline-flex items-center gap-2 rounded-full border border-[#2f3336] px-4 py-1 text-xs text-[#71767b]">
            Android APK · 100% 原生界面 · 底层极速加速
          </div>
          <h1 className="mt-5 text-5xl font-extrabold tracking-tight text-white">
            Lite <span className="text-[#1d9bf0]">X</span>
          </h1>
          <p className="mt-4 text-[#71767b] max-w-xl mx-auto">
            完全保留原生简洁界面，底层采用锁屏预渲染、静态包闪存直出、并发连接预热与遥测阻断全速驱动。
          </p>
          <div className="mt-7 flex flex-col items-center gap-3">
            <a
              href="/LiteX.apk"
              download="LiteX.apk"
              className="inline-flex items-center gap-2.5 rounded-full bg-[#1d9bf0] px-7 py-3.5 text-sm font-bold text-white shadow-lg shadow-sky-500/20 hover:bg-[#1a8cd8] active:scale-[0.98] transition"
            >
              <span>⬇</span>
              <span>下载 LiteX.apk（v2.1 原生极速版 · 24.5 KB）</span>
            </a>
            <div className="text-xs text-[#71767b]">
              包名 com.litex.app · 可直接覆盖升级 · Android 7.0+ · V2/V3 已签名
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
              交互演示：设置密码 → 锁定 → 解锁进入原生界面（或输入 adminzqh 重设）
            </p>
          </div>
        </section>
      </div>
    </div>
  );
}
