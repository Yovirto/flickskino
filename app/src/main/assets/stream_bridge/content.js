(function () {
  let port = null;

  function connect() {
    if (port) return port;
    try {
      port = browser.runtime.connect({ name: "content_frame" });
      port.onMessage.addListener((msg) => {
        if (msg && msg.type === "pause_web_videos") {
          pauseAllMediaInFrame();
        }
      });
      port.onDisconnect.addListener(() => {
        port = null;
      });
      return port;
    } catch (_) {
      return null;
    }
  }

  function pauseAllMediaInFrame() {
    const mediaElements = document.querySelectorAll("video, audio");
    for (const el of mediaElements) {
      try {
        el.muted = true;
        el.pause();
      } catch (_) {}
    }
  }

  function collectSubtitlesFromVideo(video) {
    const tracks = [];
    if (!video || !video.querySelectorAll) return tracks;
    const trackEls = video.querySelectorAll("track");
    for (const tr of trackEls) {
      const kind = (tr.getAttribute("kind") || "").toLowerCase();
      if (kind && kind !== "subtitles" && kind !== "captions") continue;
      const src = tr.src || tr.getAttribute("src");
      if (src && (src.startsWith("http://") || src.startsWith("https://"))) {
        tracks.push({
          url: src,
          language: tr.srclang || tr.getAttribute("srclang") || null,
          label: tr.label || tr.getAttribute("label") || null
        });
      }
    }
    return tracks;
  }

  function reportVideoElement(target) {
    if (!target || target.tagName !== "VIDEO") return;
    const src = target.currentSrc || target.src || "";
    const subtitles = collectSubtitlesFromVideo(target);
    const p = connect();
    if (!p) return;
    try {
      p.postMessage({
        type: "media_dom_info",
        src,
        subtitles,
        pageUrl: window.location.href,
        userAgent: navigator.userAgent
      });
    } catch (_) {}
  }

  document.addEventListener(
    "play",
    (e) => {
      if (e && e.target && e.target.tagName === "VIDEO") {
        reportVideoElement(e.target);
      }
    },
    true
  );

  document.addEventListener(
    "loadedmetadata",
    (e) => {
      if (e && e.target && e.target.tagName === "VIDEO") {
        reportVideoElement(e.target);
      }
    },
    true
  );

  connect();
})();
