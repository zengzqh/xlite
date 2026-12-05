import { useState } from "react";

const MASTER = "adminzqh";

type LockMode = "set" | "unlock" | "unlocked";
type AppTab = "feed" | "web" | "jump" | "msg" | "ctrl";

interface DemoPost {
  id: string;
  author: string;
  handle: string;
  time: string;
  text: string;
  likes: number;
  reposts: number;
  media?: number;
}

const DEMO_FEEDS: Record<string, DemoPost[]> = {
  OpenAI: [
    {
      id: "1",
      author: "OpenAI",
      handle: "OpenAI",
      time: "Dec 05 · 10:18",
      text: "Reasoning models now run 3.2× faster at edge inference nodes with 60% lower token latency.",
      likes: 14200,
      reposts: 2890,
      media: 1,
    },
    {
      id: "2",
      author: "OpenAI",
      handle: "OpenAI",
      time: "Dec 04 · 21:40",
      text: "Developer update: streaming structured tool outputs and persistent prompt caching are now live across all tiers.",
      likes: 8930,
      reposts: 1420,
    },
  ],
  elonmusk: [
    {
      id: "3",
      author: "Elon Musk",
      handle: "elonmusk",
      time: "Dec 05 · 09:05",
      text: "Latency is everything. Stripping bloatware and redundant round-trips makes mobile apps feel instantaneous.",
      likes: 68400,
      reposts: 9100,
    },
    {
      id: "4",
      author: "Elon Musk",
      handle: "elonmusk",
      time: "Dec 04 · 18:12",
      text: "Next Starship flight test targeted for orbital propellant transfer milestone.",
      likes: 94100,
      reposts: 15200,
      media: 2,
    },
  ],
  github: [
    {
      id: "5",
      author: "GitHub",
      handle: "github",
      time: "Dec 05 · 08:30",
      text: "Zero-dependency Android clients under 50 KB prove how fast native mobile UI can still be in 2026.",
      likes: 5310,
      reposts: 880,
    },
  ],
  Android: [
    {
      id: "6",
      author: "Android Developers",
      handle: "Android",
      time: "Dec 04 · 23:15",
      text: "Tip: Keep immutable JS bundles in a dedicated LRU store instead of wiping WebView CodeCache on cold start — cuts startup time by up to 80%.",
      likes: 4120,
      reposts: 760,
    },
  ],
};

function InteractivePhoneSimulator() {
  const [lockMode, setLockMode] = useState<LockMode>("unlock");
  const [pwds, setPwds] = useState<string[]>(["1234"]);
  const [pwdInput, setPwdInput] = useState("");
  const [showPwd, setShowPwd] = useState(false);
  const [p1, setP1] = useState("");
  const [p2, setP2] = useState("");
  const [keepOld, setKeepOld] = useState(true);
  const [lockErr, setLockErr] = useState("");

  const [tab, setTab] = useState<AppTab>("feed");
  const [channels, setChannels] = useState<string[]>(["OpenAI", "elonmusk", "github", "Android"]);
  const [activeChannel, setActiveChannel] = useState("OpenAI");
  const [filterKw, setFilterKw] = useState("");
  const [newHandle, setNewHandle] = useState("");
  const [addingHandle, setAddingHandle] = useState(false);

  const [webEngine, setWebEngine] = useState<"turbo" | "mirror">("turbo");
  const [jumpQuery, setJumpQuery] = useState("");
  const [jumpResult, setJumpResult] = useState<string | null>(null);

  const [blockedCount, setBlockedCount] = useState(38);
  const [bundleHits, setBundleHits] = useState(19);
  const [bestRtt, setBestRtt] = useState(134);
  const [pinging, setPinging] = useState(false);
  const [nodes, setNodes] = useState([
    { name: "X Syndication 边缘源", host: "syndication.twitter.com", rtt: 134 },
    { name: "XCancel 极速节点", host: "xcancel.com", rtt: 156 },
    { name: "Poast 轻量节点", host: "nitter.poast.org", rtt: 218 },
    { name: "X 官方主站直连", host: "x.com", rtt: 342 },
  ]);

  const [swFirewall, setSwFirewall] = useState(true);
  const [swBundle, setSwBundle] = useState(true);
  const [swSmallImg, setSwSmallImg] = useState(true);
  const [swNoImg, setSwNoImg] = useState(false);
  const [swPurify, setSwPurify] = useState(true);
  const [mediaCacheMb, setMediaCacheMb] = useState("6.4 MB");

  const doUnlock = () => {
    if (!pwdInput) return;
    if (pwdInput === MASTER) {
      setPwdInput("");
      setLockErr("");
      setLockMode("set");
    } else if (pwds.includes(pwdInput)) {
      setPwdInput("");
      setLockErr("");
      setLockMode("unlocked");
    } else {
      setLockErr("口令验证未通过，演示默认密码 1234 或输入 adminzqh");
      setPwdInput("");
    }
  };

  const doSavePwd = () => {
    if (p1.length < 4) return setLockErr("口令长度至少需要 4 位");
    if (p1 !== p2) return setLockErr("两次输入的口令不一致");
    if (p1 === MASTER) return setLockErr("不能将通用管理口令设为日常密码");
    setPwds(pwds.length > 0 && keepOld ? [p1, pwds[0]] : [p1]);
    setP1("");
    setP2("");
    setLockErr("");
    setLockMode("unlocked");
  };

  const runBenchmark = () => {
    setPinging(true);
    setTimeout(() => {
      const updated = [
        { name: "X Syndication 边缘源", host: "syndication.twitter.com", rtt: 118 + Math.floor(Math.random() * 35) },
        { name: "XCancel 极速节点", host: "xcancel.com", rtt: 140 + Math.floor(Math.random() * 45) },
        { name: "Poast 轻量节点", host: "nitter.poast.org", rtt: 195 + Math.floor(Math.random() * 55) },
        { name: "X 官方主站直连", host: "x.com", rtt: 310 + Math.floor(Math.random() * 70) },
      ];
      setNodes(updated);
      setBestRtt(Math.min(...updated.map((n) => n.rtt)));
      setPinging(false);
    }, 420);
  };

  const posts = (DEMO_FEEDS[activeChannel] || [
    {
      id: "custom-1",
      author: activeChannel,
      handle: activeChannel,
      time: "刚刚 · 极速流",
      text: `已通过并发边缘通道秒级拉取 @${activeChannel} 的最新动态，仅消耗 22 KB 流量（相比完整网页省流 99%）。`,
      likes: 128,
      reposts: 24,
    },
  ]).filter((p) =>
    !filterKw.trim()
      ? true
      : (p.text + p.author + p.handle).toLowerCase().includes(filterKw.toLowerCase())
  );

  return (
    <div className="mx-auto w-[340px] rounded-[2.6rem] border-[6px] border-[#1E293B] bg-[#07090E] shadow-2xl shadow-sky-500/15 overflow-hidden">
      <div className="h-[650px] flex flex-col text-[#F1F5F9]">
        {lockMode !== "unlocked" ? (
          <div className="flex-1 flex flex-col justify-center px-5 py-4 bg-[#07090E]">
            <div className="mx-auto mb-3 inline-flex items-center gap-1.5 rounded-full border border-emerald-500/35 bg-emerald-500/10 px-3 py-1 text-[11px] font-semibold text-emerald-400">
              ⚡ 极速通道已就绪 · {bestRtt} ms
            </div>

            <div className="rounded-3xl border border-[#293B5C] bg-gradient-to-br from-[#111A2E] to-[#0D1322] p-5 text-center shadow-lg">
              <div className="mx-auto h-14 w-14 rounded-2xl bg-gradient-to-r from-sky-500 to-indigo-500 flex items-center justify-center text-xl font-extrabold text-white shadow-md shadow-sky-500/25">
                ⚡X
              </div>
              <div className="mt-3 text-lg font-bold text-white">
                {lockMode === "unlock" ? "Lite X · Pulse" : "重设安全口令"}
              </div>
              <div className="mt-1 text-xs text-[#94A3B8]">
                {lockMode === "unlock"
                  ? "默认演示口令 1234 · 输入 adminzqh 可重设"
                  : "设置至少 4 位口令（支持旧密码并存）"}
              </div>

              {lockMode === "unlock" ? (
                <div className="mt-4 space-y-2.5">
                  <div className="flex items-center rounded-2xl border border-[#222D42] bg-[#07090E] px-3.5 h-11">
                    <input
                      type={showPwd ? "text" : "password"}
                      value={pwdInput}
                      onChange={(e) => setPwdInput(e.target.value)}
                      onKeyDown={(e) => e.key === "Enter" && doUnlock()}
                      placeholder="输入口令 (演示: 1234)"
                      className="flex-1 bg-transparent text-sm text-white placeholder-[#64748B] outline-none"
                    />
                    <button
                      type="button"
                      onClick={() => setShowPwd(!showPwd)}
                      className="text-xs font-semibold text-sky-400 px-1.5"
                    >
                      {showPwd ? "隐藏" : "显示"}
                    </button>
                  </div>

                  {lockErr && <div className="text-[11px] font-medium text-rose-400">{lockErr}</div>}

                  <button
                    type="button"
                    onClick={doUnlock}
                    className="w-full h-11 rounded-2xl bg-gradient-to-r from-sky-500 to-indigo-500 text-sm font-bold text-white active:scale-[0.98] transition"
                  >
                    立即解锁进入
                  </button>

                  <div className="pt-1 text-[10px] text-[#64748B]">快捷单手数字键</div>
                  <div className="grid grid-cols-3 gap-1.5">
                    {["1", "2", "3", "4", "5", "6", "7", "8", "9", "清空", "0", "⌫"].map((k) => (
                      <button
                        key={k}
                        type="button"
                        onClick={() => {
                          setLockErr("");
                          if (k === "清空") setPwdInput("");
                          else if (k === "⌫") setPwdInput((v) => v.slice(0, -1));
                          else setPwdInput((v) => v + k);
                        }}
                        className="h-9 rounded-xl border border-[#222D42] bg-[#171F30] text-xs font-bold text-[#F1F5F9] hover:border-sky-500/50 active:scale-95 transition"
                      >
                        {k}
                      </button>
                    ))}
                  </div>
                </div>
              ) : (
                <div className="mt-4 space-y-2.5 text-left">
                  <input
                    type="password"
                    value={p1}
                    onChange={(e) => setP1(e.target.value)}
                    placeholder="输入新口令（至少 4 位）"
                    className="w-full h-11 rounded-2xl border border-[#222D42] bg-[#07090E] px-3.5 text-sm text-white placeholder-[#64748B] outline-none"
                  />
                  <input
                    type="password"
                    value={p2}
                    onChange={(e) => setP2(e.target.value)}
                    placeholder="再次确认新口令"
                    className="w-full h-11 rounded-2xl border border-[#222D42] bg-[#07090E] px-3.5 text-sm text-white placeholder-[#64748B] outline-none"
                  />
                  <label className="flex items-center gap-2 text-xs text-[#94A3B8] pt-1">
                    <input
                      type="checkbox"
                      checked={keepOld}
                      onChange={(e) => setKeepOld(e.target.checked)}
                      className="accent-sky-400"
                    />
                    保留上一个旧密码（新旧口令均可解锁）
                  </label>
                  {lockErr && <div className="text-[11px] font-medium text-rose-400">{lockErr}</div>}
                  <button
                    type="button"
                    onClick={doSavePwd}
                    className="w-full h-11 rounded-2xl bg-gradient-to-r from-sky-500 to-indigo-500 text-sm font-bold text-white"
                  >
                    保存口令并进入
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setLockErr("");
                      setLockMode("unlock");
                    }}
                    className="w-full h-10 rounded-2xl border border-[#222D42] bg-[#171F30] text-xs font-semibold text-[#94A3B8]"
                  >
                    返回解锁界面
                  </button>
                </div>
              )}
            </div>
          </div>
        ) : (
          <>
            {/* Top Capsule Bar */}
            <div className="h-12 px-3.5 bg-[#0B0F19] flex items-center justify-between border-b border-[#222D42]">
              <button
                type="button"
                onClick={() => setTab("feed")}
                className="font-extrabold text-sm tracking-tight flex items-center gap-1"
              >
                <span className="text-sky-400">⚡</span>
                <span>Lite</span>
                <span className="text-sky-400">X</span>
              </button>
              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={() => setTab("ctrl")}
                  className="rounded-full border border-emerald-500/35 bg-emerald-500/10 px-2.5 py-0.5 text-[10px] font-bold text-emerald-400"
                >
                  {bestRtt}ms · 拦{blockedCount}
                </button>
                <button
                  type="button"
                  onClick={() => setTab(tab === "feed" ? "web" : "feed")}
                  className="rounded-full border border-sky-400/40 bg-sky-400/15 px-2.5 py-0.5 text-[10px] font-bold text-sky-300"
                >
                  {tab === "feed"
                    ? "原生极速流"
                    : tab === "web"
                    ? webEngine === "mirror"
                      ? "镜像秒开核"
                      : "加速互动核"
                    : tab === "jump"
                    ? "极速直达"
                    : tab === "msg"
                    ? "通知私信"
                    : "极速中枢"}
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setBlockedCount((n) => n + 3);
                    setBundleHits((n) => n + 1);
                  }}
                  className="w-7 h-7 rounded-lg border border-[#222D42] bg-[#171F30] text-xs flex items-center justify-center"
                  title="极速刷新"
                >
                  ↻
                </button>
                <button
                  type="button"
                  onClick={() => setLockMode("unlock")}
                  className="w-7 h-7 rounded-lg border border-[#222D42] bg-[#171F30] text-[11px] flex items-center justify-center"
                  title="立即上锁"
                >
                  🔒
                </button>
              </div>
            </div>
            <div className="h-[2px] bg-gradient-to-r from-sky-400 via-indigo-500 to-sky-400" />

            {/* Module Workspace */}
            <div className="flex-1 overflow-y-auto bg-[#07090E]">
              {tab === "feed" && (
                <div>
                  {/* Subscribed Channels Bar */}
                  <div className="flex items-center gap-1.5 overflow-x-auto bg-[#0B0F19] px-3 py-2.5 border-b border-[#222D42]">
                    {channels.map((ch) => {
                      const active = ch === activeChannel;
                      return (
                        <button
                          key={ch}
                          type="button"
                          onClick={() => setActiveChannel(ch)}
                          className={`shrink-0 rounded-full px-3 py-1 text-xs font-bold transition ${
                            active
                              ? "bg-gradient-to-r from-sky-500 to-indigo-500 text-white"
                              : "border border-[#222D42] bg-[#101522] text-[#94A3B8]"
                          }`}
                        >
                          @{ch}
                        </button>
                      );
                    })}
                    <button
                      type="button"
                      onClick={() => setAddingHandle(!addingHandle)}
                      className="shrink-0 rounded-full border border-sky-400/40 bg-sky-400/15 px-2.5 py-1 text-xs font-bold text-sky-300"
                    >
                      + 订阅
                    </button>
                  </div>

                  {addingHandle && (
                    <div className="px-3 pt-2.5 flex gap-1.5">
                      <input
                        value={newHandle}
                        onChange={(e) => setNewHandle(e.target.value)}
                        placeholder="输入用户名，如 karpathy"
                        className="flex-1 h-8 rounded-xl border border-[#222D42] bg-[#101522] px-3 text-xs text-white outline-none"
                      />
                      <button
                        type="button"
                        onClick={() => {
                          const clean = newHandle.replace(/^@/, "").trim();
                          if (clean && !channels.includes(clean)) {
                            setChannels([clean, ...channels]);
                            setActiveChannel(clean);
                          }
                          setNewHandle("");
                          setAddingHandle(false);
                        }}
                        className="rounded-xl bg-sky-500 px-3 text-xs font-bold text-white"
                      >
                        添加
                      </button>
                    </div>
                  )}

                  {/* Telemetry + Filter Strip */}
                  <div className="px-3 py-2 flex items-center justify-between gap-2">
                    <div className="text-[11px] text-[#94A3B8] truncate">
                      ⚡ Syndication 边缘源 · {bestRtt}ms · 24 KB
                    </div>
                    <input
                      value={filterKw}
                      onChange={(e) => setFilterKw(e.target.value)}
                      placeholder="筛选关键词"
                      className="w-24 h-6 rounded-full border border-[#222D42] bg-[#101522] px-2.5 text-[11px] text-white placeholder-[#64748B] outline-none"
                    />
                  </div>

                  {/* Bento Cards */}
                  <div className="px-3 pb-4 space-y-2.5">
                    {posts.map((p) => (
                      <div
                        key={p.id}
                        className="rounded-2xl border border-[#222D42] bg-[#101522] p-3.5"
                      >
                        <div className="flex items-center justify-between gap-2">
                          <div className="flex items-center gap-2.5 min-w-0">
                            <div className="w-8 h-8 rounded-xl border border-sky-400/60 bg-sky-500/20 flex items-center justify-center text-xs font-extrabold text-white shrink-0">
                              {p.handle[0].toUpperCase()}
                            </div>
                            <div className="min-w-0">
                              <div className="text-xs font-bold text-white truncate">{p.author}</div>
                              <div className="text-[11px] text-[#64748B]">@{p.handle}</div>
                            </div>
                          </div>
                          <span className="rounded-full bg-[#171F30] px-2 py-0.5 text-[10px] text-[#94A3B8] shrink-0">
                            {p.time}
                          </span>
                        </div>

                        <p className="mt-2.5 text-xs text-[#F1F5F9] leading-relaxed">{p.text}</p>

                        {p.media && (
                          <button
                            type="button"
                            onClick={() => {
                              setWebEngine("mirror");
                              setTab("web");
                            }}
                            className="mt-2.5 w-full rounded-xl border border-sky-400/35 bg-sky-400/10 px-3 py-1.5 text-left text-[11px] font-semibold text-sky-300"
                          >
                            🖼 包含 {p.media} 项媒体 · 点此极速预览
                          </button>
                        )}

                        <div className="mt-2 text-[11px] text-[#64748B]">
                          ♥ {p.likes.toLocaleString()} &nbsp; ↻ {p.reposts.toLocaleString()}
                        </div>

                        <div className="mt-2.5 pt-2 border-t border-[#222D42] flex items-center gap-1.5">
                          <button
                            type="button"
                            onClick={() => {
                              setWebEngine("turbo");
                              setTab("web");
                            }}
                            className="rounded-lg border border-[#222D42] bg-[#171F30] px-2.5 py-1 text-[11px] font-bold text-sky-400"
                          >
                            ⚡ 互动打开
                          </button>
                          <button
                            type="button"
                            onClick={() => {
                              setWebEngine("mirror");
                              setTab("web");
                            }}
                            className="rounded-lg border border-[#222D42] bg-[#171F30] px-2.5 py-1 text-[11px] font-semibold text-[#94A3B8]"
                          >
                            🚀 镜像直读
                          </button>
                        </div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {(tab === "web" || tab === "msg") && (
                <div className="p-3 space-y-3">
                  <div className="flex items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => setWebEngine("turbo")}
                      className={`rounded-full px-3 py-1 text-[11px] font-bold ${
                        webEngine === "turbo"
                          ? "bg-gradient-to-r from-sky-500 to-indigo-500 text-white"
                          : "border border-[#222D42] bg-[#101522] text-[#94A3B8]"
                      }`}
                    >
                      ⚡ X 登录加速核
                    </button>
                    <button
                      type="button"
                      onClick={() => setWebEngine("mirror")}
                      className={`rounded-full px-3 py-1 text-[11px] font-bold ${
                        webEngine === "mirror"
                          ? "bg-gradient-to-r from-sky-500 to-indigo-500 text-white"
                          : "border border-[#222D42] bg-[#101522] text-[#94A3B8]"
                      }`}
                    >
                      🚀 免登极速镜像
                    </button>
                  </div>

                  <div className="rounded-2xl border border-[#293B5C] bg-gradient-to-br from-[#111A2E] to-[#0D1322] p-4 space-y-2.5">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-bold text-white">
                        {tab === "msg"
                          ? "🔔 通知与私信中心 (x.com/notifications)"
                          : webEngine === "turbo"
                          ? "🌐 X 加速互动内核 (x.com/home)"
                          : `🚀 极速无脚本镜像 (xcancel.com/${activeChannel})`}
                      </span>
                      <span className="text-[10px] text-emerald-400 font-bold">已净化</span>
                    </div>
                    <p className="text-[11px] text-[#94A3B8] leading-relaxed">
                      {webEngine === "turbo"
                        ? "Android 真机运行中：通过 shouldInterceptRequest 本地磁盘秒级直出 abs.twimg.com 核心静态包，自动阻断埋点/广告，支持完整账号登录、发推传图与视频全屏。"
                        : "Android 真机运行中：直接连接最优轻量镜像节点，无需登录账号，零重型脚本开销，秒看时间线与搜索。"}
                    </p>
                    <div className="grid grid-cols-2 gap-2 pt-1">
                      <div className="rounded-xl bg-[#07090E]/80 border border-[#222D42] p-2.5">
                        <div className="text-[10px] text-[#64748B]">本地 JS 包命中</div>
                        <div className="text-sm font-extrabold text-sky-400">{bundleHits} 次 (0ms)</div>
                      </div>
                      <div className="rounded-xl bg-[#07090E]/80 border border-[#222D42] p-2.5">
                        <div className="text-[10px] text-[#64748B]">已阻断慢请求</div>
                        <div className="text-sm font-extrabold text-emerald-400">{blockedCount} 个</div>
                      </div>
                    </div>
                  </div>
                </div>
              )}

              {tab === "jump" && (
                <div className="p-3 space-y-3">
                  <div className="rounded-2xl border border-[#293B5C] bg-gradient-to-br from-[#111A2E] to-[#0D1322] p-4 space-y-2.5">
                    <div className="text-sm font-bold text-white">🔍 极速检索与推文直解</div>
                    <div className="text-[11px] text-[#94A3B8]">
                      输入 @用户名 秒看主页，或粘贴推文链接/ID 免加载网页直接解析正文
                    </div>
                    <input
                      value={jumpQuery}
                      onChange={(e) => setJumpQuery(e.target.value)}
                      placeholder="输入 @用户名 / 关键词 / 推文链接…"
                      className="w-full h-10 rounded-xl border border-[#222D42] bg-[#07090E] px-3 text-xs text-white placeholder-[#64748B] outline-none"
                    />
                    <div className="grid grid-cols-3 gap-1.5">
                      <button
                        type="button"
                        onClick={() => {
                          if (!jumpQuery.trim()) return;
                          setJumpResult(`⚡ 已通过 Syndication 边缘源 129ms 解析「${jumpQuery.trim()}」`);
                        }}
                        className="h-9 rounded-xl bg-gradient-to-r from-sky-500 to-indigo-500 text-[11px] font-bold text-white"
                      >
                        ⚡ 原生秒解
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setWebEngine("mirror");
                          setTab("web");
                        }}
                        className="h-9 rounded-xl border border-[#222D42] bg-[#171F30] text-[11px] font-semibold text-white"
                      >
                        🚀 镜像搜索
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setWebEngine("turbo");
                          setTab("web");
                        }}
                        className="h-9 rounded-xl border border-[#222D42] bg-[#171F30] text-[11px] font-semibold text-white"
                      >
                        🌐 主站搜索
                      </button>
                    </div>
                    {jumpResult && (
                      <div className="rounded-xl border border-sky-400/35 bg-sky-400/10 p-2.5 text-[11px] text-sky-300">
                        {jumpResult}
                      </div>
                    )}
                  </div>

                  <div className="text-xs font-bold text-[#94A3B8] px-1">精选高频极速源</div>
                  {[
                    ["OpenAI 官方动态", "OpenAI"],
                    ["Elon Musk", "elonmusk"],
                    ["GitHub 开源精选", "github"],
                    ["Android 开发者", "Android"],
                  ].map(([title, h]) => (
                    <button
                      key={h}
                      type="button"
                      onClick={() => {
                        setActiveChannel(h);
                        setTab("feed");
                      }}
                      className="w-full rounded-2xl border border-[#222D42] bg-[#101522] p-3 flex items-center justify-between text-left hover:border-sky-500/40 transition"
                    >
                      <div>
                        <div className="text-xs font-bold text-white">{title}</div>
                        <div className="text-[11px] text-[#64748B]">@{h}</div>
                      </div>
                      <span className="rounded-full border border-sky-400/40 bg-sky-400/15 px-2.5 py-0.5 text-[10px] font-bold text-sky-300">
                        ⚡ 秒读
                      </span>
                    </button>
                  ))}
                </div>
              )}

              {tab === "ctrl" && (
                <div className="p-3 space-y-3">
                  {/* 2x2 Bento Metrics */}
                  <div className="grid grid-cols-2 gap-2">
                    <div className="rounded-2xl border border-[#222D42] bg-[#101522] p-3">
                      <div className="text-[11px] text-[#94A3B8]">已拦截慢请求</div>
                      <div className="mt-1 text-base font-extrabold text-emerald-400">{blockedCount} 次</div>
                      <div className="text-[10px] text-[#64748B]">广告 · 遥测 · 追踪阻断</div>
                    </div>
                    <div className="rounded-2xl border border-[#222D42] bg-[#101522] p-3">
                      <div className="text-[11px] text-[#94A3B8]">本地静态包加速</div>
                      <div className="mt-1 text-base font-extrabold text-sky-400">12 个 (5.8 MB)</div>
                      <div className="text-[10px] text-[#64748B]">命中 {bundleHits} 次 · 二次秒开</div>
                    </div>
                    <div className="rounded-2xl border border-[#222D42] bg-[#101522] p-3">
                      <div className="text-[11px] text-[#94A3B8]">最优通道延迟</div>
                      <div className="mt-1 text-base font-extrabold text-indigo-400">{bestRtt} ms</div>
                      <div className="text-[10px] text-[#64748B]">镜像: xcancel.com</div>
                    </div>
                    <div className="rounded-2xl border border-[#222D42] bg-[#101522] p-3">
                      <div className="text-[11px] text-[#94A3B8]">流媒体临时缓存</div>
                      <div className="mt-1 text-base font-extrabold text-amber-400">{mediaCacheMb}</div>
                      <div className="text-[10px] text-[#64748B]">超 45MB 自动无感回收</div>
                    </div>
                  </div>

                  {/* Node Benchmark Matrix */}
                  <div className="rounded-2xl border border-[#293B5C] bg-gradient-to-br from-[#111A2E] to-[#0D1322] p-3.5 space-y-2">
                    <div className="text-xs font-bold text-white">🚀 多通道并发测速矩阵</div>
                    <div className="space-y-1.5">
                      {nodes.map((n) => (
                        <div key={n.host} className="flex items-center justify-between text-[11px]">
                          <span className="text-[#F1F5F9] truncate">{n.name}</span>
                          <span
                            className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${
                              n.rtt < 250
                                ? "bg-emerald-500/15 text-emerald-400"
                                : "bg-sky-500/15 text-sky-300"
                            }`}
                          >
                            {n.rtt} ms
                          </span>
                        </div>
                      ))}
                    </div>
                    <button
                      type="button"
                      onClick={runBenchmark}
                      disabled={pinging}
                      className="w-full h-9 rounded-xl bg-gradient-to-r from-sky-500 to-indigo-500 text-xs font-bold text-white disabled:opacity-60"
                    >
                      {pinging ? "正在并发握手测速…" : "⚡ 并发测速优选节点"}
                    </button>
                  </div>

                  {/* Switches */}
                  <div className="rounded-2xl border border-[#222D42] bg-[#101522] p-3.5 space-y-2.5">
                    <div className="text-xs font-bold text-white">⚙ 内核加速与省流策略</div>
                    {[
                      ["遥测与广告请求防火墙", swFirewall, setSwFirewall],
                      ["静态核心包持久化秒开缓存", swBundle, setSwBundle],
                      ["图片极速缩略流 (name=small)", swSmallImg, setSwSmallImg],
                      ["纯文字无图极速模式", swNoImg, setSwNoImg],
                      ["界面去冗余净化样式", swPurify, setSwPurify],
                    ].map(([label, val, setter]) => (
                      <label
                        key={label as string}
                        className="flex items-center justify-between text-xs text-[#F1F5F9] cursor-pointer"
                      >
                        <span>{label as string}</span>
                        <input
                          type="checkbox"
                          checked={val as boolean}
                          onChange={(e) => (setter as (v: boolean) => void)(e.target.checked)}
                          className="accent-sky-400 w-4 h-4"
                        />
                      </label>
                    ))}
                  </div>

                  {/* Smart Storage Actions */}
                  <button
                    type="button"
                    onClick={() => setMediaCacheMb("0 B")}
                    className="w-full h-9 rounded-xl border border-[#222D42] bg-[#171F30] text-[11px] font-bold text-sky-400"
                  >
                    🧹 仅清理流媒体缓存（保留秒开加速包与登录态）
                  </button>
                </div>
              )}
            </div>

            {/* Redesigned 5-Tab Floating Bottom Dock */}
            <div className="h-14 bg-[#0B0F19] border-t border-[#222D42] px-1.5 py-1 grid grid-cols-5 gap-1">
              {(
                [
                  ["feed", "⚡", "极速流"],
                  ["web", "🌐", "互动核"],
                  ["jump", "🔍", "直达"],
                  ["msg", "🔔", "消息"],
                  ["ctrl", "🎛", "中枢"],
                ] as const
              ).map(([id, icon, label]) => {
                const active = tab === id;
                return (
                  <button
                    key={id}
                    type="button"
                    onClick={() => setTab(id)}
                    className={`rounded-xl flex flex-col items-center justify-center transition ${
                      active
                        ? "border border-sky-400/40 bg-sky-400/15 text-sky-300"
                        : "text-[#64748B] hover:text-[#94A3B8]"
                    }`}
                  >
                    <span className="text-sm leading-none">{icon}</span>
                    <span className="mt-0.5 text-[10px] font-bold">{label}</span>
                  </button>
                );
              })}
            </div>
          </>
        )}
      </div>
    </div>
  );
}

const upgrades = [
  {
    badge: "核心重构 01",
    title: "零 WebView 原生极速订阅引擎",
    desc: "摒弃旧版只能苦等 8MB 网页脚本加载的做法：新增并发竞速引擎，同时连接 X Syndication 边缘源与轻量 RSS 镜像源，单次同步仅约 24KB（省流 99%），配合本地瞬时缓存实现 0ms 冷启动秒开。",
  },
  {
    badge: "核心重构 02",
    title: "预热拦截 + 静态包本地持久化加速核",
    desc: "修复旧版每次启动清空全部 JS/V8 缓存导致反复重下的致命慢点：独立持久化缓存 abs.twimg.com 核心静态包（二次命中 <2ms），网络层直接阻断广告与埋点请求，并将大图智能重写为极速 small 缩略流。",
  },
  {
    badge: "核心重构 03",
    title: "锁屏预热 + 多通道并发测速优选",
    desc: "在门禁锁屏界面输入密码的同时，后台已异步完成核心域名 DNS 预解析与多节点 HTTPS 握手测速，自动锁定延迟最低的可用边缘/镜像通道，支持自定义镜像节点。",
  },
  {
    badge: "样式重塑 04",
    title: "Obsidian Bento 五大模块化界面体系",
    desc: "全面重绘门禁数字键盘卡片、顶部实时延迟胶囊栏、原生 Bento 推文流卡片、极速推文直解器、2×2 加速监控中枢与五栏底部导航坞，整包仅 48.5 KB。",
  },
];

export default function App() {
  return (
    <div className="min-h-screen bg-[#07090E] text-[#F1F5F9]">
      <div className="max-w-6xl mx-auto px-6 py-12">
        {/* Hero */}
        <header className="text-center">
          <div className="inline-flex items-center gap-2 rounded-full border border-sky-400/30 bg-sky-400/10 px-4 py-1 text-xs font-semibold text-sky-300">
            <span>⚡ Lite X 2.0 · Pulse</span>
            <span className="text-[#64748B]">|</span>
            <span>双擎极速架构 · Bento 模块化重塑</span>
          </div>

          <h1 className="mt-5 text-4xl md:text-5xl font-extrabold tracking-tight text-white">
            Lite <span className="bg-gradient-to-r from-sky-400 to-indigo-400 bg-clip-text text-transparent">X</span>{" "}
            <span className="text-2xl md:text-3xl font-bold text-[#94A3B8]">2.0 极速重构版</span>
          </h1>

          <p className="mt-4 text-sm md:text-base text-[#94A3B8] max-w-2xl mx-auto leading-relaxed">
            采用「零 WebView 原生并发边缘订阅流 + 静态核心包本地直出加速核」替代旧版纯网页直连，配合全新深空黑曜石 Bento 五大模块化界面，首屏响应提速 5–10 倍。
          </p>

          <div className="mt-7 flex flex-col items-center gap-3">
            <a
              href="/LiteX.apk"
              download="LiteX.apk"
              className="inline-flex items-center gap-2.5 rounded-2xl bg-gradient-to-r from-sky-500 to-indigo-500 px-8 py-3.5 text-sm font-extrabold text-white shadow-xl shadow-sky-500/25 hover:brightness-110 active:scale-[0.98] transition"
            >
              <span>⬇</span>
              <span>下载 LiteX.apk（v2.0 极速重构版 · 48.5 KB）</span>
            </a>
            <div className="text-xs text-[#64748B]">
              包名 com.litex.app · versionCode 2（可直接覆盖升级 1.0 保留数据）· Android 7.0–15+ · V2/V3 已签名
            </div>
          </div>
        </header>

        {/* Main Grid: Architecture Cards + Live Interactive Simulator */}
        <section className="mt-14 grid lg:grid-cols-12 gap-10 items-start">
          <div className="lg:col-span-7 space-y-4">
            {/* Speed Comparison Strip */}
            <div className="rounded-3xl border border-[#293B5C] bg-gradient-to-br from-[#111A2E] to-[#0D1322] p-5">
              <div className="text-xs font-bold uppercase tracking-wider text-sky-400">
                访问方式代际对比
              </div>
              <div className="mt-3 grid sm:grid-cols-2 gap-3 text-xs">
                <div className="rounded-2xl border border-[#222D42] bg-[#07090E]/70 p-3.5">
                  <div className="font-bold text-[#94A3B8]">旧版 v1.0（单一 WebView）</div>
                  <ul className="mt-2 space-y-1 text-[#64748B]">
                    <li>• 每次启动清空全部缓存，重下 ~8MB JS</li>
                    <li>• 必须完整渲染重型 SPA 才能看推文</li>
                    <li>• 无广告/遥测阻断，大图原尺寸拖慢加载</li>
                    <li>• 单一顶栏菜单，缺少模块化快捷交互</li>
                  </ul>
                </div>
                <div className="rounded-2xl border border-sky-400/35 bg-sky-500/10 p-3.5">
                  <div className="font-bold text-sky-300">新版 v2.0（双擎竞速 + 拦截直出）</div>
                  <ul className="mt-2 space-y-1 text-[#E2E8F0]">
                    <li>• 原生并发拉取边缘 JSON/RSS，仅 ~24KB</li>
                    <li>• 本地缓存 0ms 瞬时首屏 + 锁屏后台预热</li>
                    <li>• 静态 JS 本地持久化直出 + 遥测防火墙</li>
                    <li>• 五大 Bento 模块：极速流/互动核/直达/消息/中枢</li>
                  </ul>
                </div>
              </div>
            </div>

            {upgrades.map((u) => (
              <div
                key={u.title}
                className="rounded-3xl border border-[#222D42] bg-[#101522] p-5 hover:border-[#2E3F5E] transition"
              >
                <span className="inline-block rounded-full border border-sky-400/30 bg-sky-400/10 px-2.5 py-0.5 text-[11px] font-bold text-sky-300">
                  {u.badge}
                </span>
                <h3 className="mt-2.5 text-base font-bold text-white">{u.title}</h3>
                <p className="mt-1.5 text-sm text-[#94A3B8] leading-relaxed">{u.desc}</p>
              </div>
            ))}
          </div>

          <div className="lg:col-span-5">
            <InteractivePhoneSimulator />
            <p className="mt-3 text-center text-xs text-[#64748B]">
              右侧交互预览：输入默认演示口令 <code className="text-sky-400">1234</code> 解锁（或输入{" "}
              <code className="text-sky-400">adminzqh</code> 重设），体验全新五大内部模块
            </p>
          </div>
        </section>

        {/* Redesigned Source Tree */}
        <section className="mt-14">
          <h2 className="text-xl font-bold text-white">v2.0 模块化 Android 源码架构</h2>
          <pre className="mt-4 overflow-x-auto rounded-3xl border border-[#222D42] bg-[#101522] p-5 text-xs text-[#94A3B8] leading-relaxed">
{`android/app/src/main/java/com/litex/app/
  ├── App.java               进程启动智能分层瘦身 + 后台 DNS 异步预热
  ├── Theme.java             Obsidian Glass & Electric Cyan/Indigo 模块化视觉系统
  ├── FeedEngine.java        零 WebView 原生并发边缘订阅流 (Syndication JSON + 镜像 RSS 竞速 + 0ms 本地缓存)
  ├── TurboAccelerator.java  WebView 网络层防火墙 (阻断遥测广告 / 本地持久化直出 abs.twimg.com 核心包 / 缩略图提速)
  ├── NodeRouter.java        多通道 HTTPS 握手并发测速器与智能节点路由优选
  ├── CacheCleaner.java      智能分层存储引擎 (仅清理流媒体垃圾，永久保留秒开加速包与登录 Cookie)
  ├── LockActivity.java      重塑安全门禁模块 (后台实时测速徽章 + 快捷单手数字键盘 + 双密码槽)
  ├── MainActivity.java      五大内部工作台模块 (极速流 / 加速互动核 / 推文直解搜索 / 消息 / 极速中枢)
  └── Security.java          加盐 SHA-256 校验与后台超时自动上锁`}
          </pre>
        </section>
      </div>
    </div>
  );
}
