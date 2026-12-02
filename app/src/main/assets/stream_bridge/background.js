(function () {
  const NATIVE_APP_ID = "kinokino_bridge";
  const ALLOWED_HEADER_NAMES = new Set(["referer", "origin", "user-agent", "cookie"]);
  const IGNORED_PATH_PATTERNS = [
    ".ts",
    ".m4s",
    ".aac",
    ".vtt",
    ".srt",
    ".ass",
    ".jpg",
    ".jpeg",
    ".png",
    ".webp",
    ".gif",
    ".woff",
    ".woff2",
    ".css",
    ".js",
    "doubleclick.net",
    "googlesyndication",
    "mc.yandex.ru",
    "analytics",
    "preroll",
    "vast",
    "vpaid"
  ];

  let nativePort = null;
  const framePorts = new Set();
  const pendingRequests = new Map();
  const recentUrls = new Map();
  let latestSubtitles = [];

  function connectNativePort() {
    if (nativePort) return nativePort;
    try {
      const port = browser.runtime.connectNative(NATIVE_APP_ID);
      port.onMessage.addListener((message) => {
        if (message && message.type === "pause_web_videos") {
          for (const framePort of framePorts) {
            try {
              framePort.postMessage({ type: "pause_web_videos" });
            } catch (_) {}
          }
        }
      });
      port.onDisconnect.addListener(() => {
        nativePort = null;
        setTimeout(connectNativePort, 1000);
      });
      nativePort = port;
      return port;
    } catch (_) {
      return null;
    }
  }

  function sendToNative(payload) {
    const port = connectNativePort();
    if (port) {
      try {
        port.postMessage(payload);
        return;
      } catch (_) {
        nativePort = null;
      }
    }
    try {
      browser.runtime.sendNativeMessage(NATIVE_APP_ID, payload).catch(() => {});
    } catch (_) {}
  }

  function classifyStreamUrl(url, contentType) {
    if (!url || typeof url !== "string") return null;
    const lower = url.toLowerCase();
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
      return null;
    }

    const pathOnly = lower.split("?")[0].split("#")[0];
    for (const ignored of IGNORED_PATH_PATTERNS) {
      if (pathOnly.endsWith(ignored) || lower.includes(ignored + "/") || lower.includes("/" + ignored)) {
        if (ignored.startsWith(".") && pathOnly.endsWith(ignored)) return null;
        if (!ignored.startsWith(".") && lower.includes(ignored)) return null;
      }
    }

    if (pathOnly.endsWith(".m3u8") || lower.includes(".m3u8?")) {
      return "application/x-mpegURL";
    }
    if (pathOnly.endsWith(".mpd") || lower.includes(".mpd?")) {
      return "application/dash+xml";
    }
    if (pathOnly.endsWith(".mp4") || lower.includes(".mp4?")) {
      return "video/mp4";
    }

    if (contentType) {
      const ct = contentType.toLowerCase();
      if (ct.includes("application/vnd.apple.mpegurl") || ct.includes("application/x-mpegurl")) {
        return "application/x-mpegURL";
      }
      if (ct.includes("application/dash+xml")) {
        return "application/dash+xml";
      }
      if (ct.includes("video/mp4")) {
        return "video/mp4";
      }
    }
    return null;
  }

  function extractAllowedHeaders(requestHeaders) {
    const result = {};
    if (!Array.isArray(requestHeaders)) return result;
    for (const h of requestHeaders) {
      if (!h || !h.name || !h.value) continue;
      const lowerName = h.name.toLowerCase();
      if (ALLOWED_HEADER_NAMES.has(lowerName)) {
        result[h.name] = h.value;
      }
    }
    return result;
  }

  async function enrichCookieAndEmit(url, mimeType, headers, subtitles) {
    const now = Date.now();
    const lastSent = recentUrls.get(url) || 0;
    if (now - lastSent < 3000) return;
    recentUrls.set(url, now);

    // Prune old entries
    if (recentUrls.size > 40) {
      for (const [k, t] of recentUrls.entries()) {
        if (now - t > 15000) recentUrls.delete(k);
      }
    }

    const finalHeaders = Object.assign({}, headers || {});
    const hasCookie = Object.keys(finalHeaders).some((k) => k.toLowerCase() === "cookie");
    if (!hasCookie && browser.cookies && browser.cookies.getAll) {
      try {
        const cookies = await browser.cookies.getAll({ url });
        if (Array.isArray(cookies) && cookies.length > 0) {
          finalHeaders["Cookie"] = cookies.map((c) => `${c.name}=${c.value}`).join("; ");
        }
      } catch (_) {}
    }

    sendToNative({
      type: "stream_detected",
      url,
      mimeType,
      headers: finalHeaders,
      subtitles: subtitles || latestSubtitles || []
    });
  }

  browser.runtime.onConnect.addListener((port) => {
    if (port.name !== "content_frame") return;
    framePorts.add(port);
    port.onMessage.addListener((msg) => {
      if (!msg) return;
      if (msg.type === "media_dom_info") {
        if (Array.isArray(msg.subtitles) && msg.subtitles.length > 0) {
          latestSubtitles = msg.subtitles;
        }
        const directMime = classifyStreamUrl(msg.src, null);
        if (directMime) {
          const headers = {};
          if (msg.pageUrl) headers["Referer"] = msg.pageUrl;
          if (msg.userAgent) headers["User-Agent"] = msg.userAgent;
          enrichCookieAndEmit(msg.src, directMime, headers, msg.subtitles);
        }
      }
    });
    port.onDisconnect.addListener(() => {
      framePorts.delete(port);
    });
  });

  if (browser.webRequest) {
    browser.webRequest.onBeforeSendHeaders.addListener(
      (details) => {
        if (!details || !details.url) return;
        const headers = extractAllowedHeaders(details.requestHeaders);
        if (!headers["Referer"] && !headers["referer"] && details.originUrl) {
          headers["Referer"] = details.originUrl;
        }
        pendingRequests.set(details.requestId, {
          url: details.url,
          headers,
          time: Date.now()
        });

        const mime = classifyStreamUrl(details.url, null);
        if (mime) {
          enrichCookieAndEmit(details.url, mime, headers, latestSubtitles);
        }
      },
      { urls: ["<all_urls>"], types: ["media", "xmlhttprequest", "other"] },
      ["requestHeaders"]
    );

    browser.webRequest.onHeadersReceived.addListener(
      (details) => {
        if (!details || !details.url) return;
        if (details.statusCode && details.statusCode >= 400) {
          pendingRequests.delete(details.requestId);
          return;
        }

        let contentType = null;
        let contentLength = 0;
        if (Array.isArray(details.responseHeaders)) {
          for (const h of details.responseHeaders) {
            if (!h || !h.name) continue;
            const n = h.name.toLowerCase();
            if (n === "content-type") contentType = h.value;
            if (n === "content-length") contentLength = parseInt(h.value || "0", 10) || 0;
          }
        }

        const mime = classifyStreamUrl(details.url, contentType);
        const pending = pendingRequests.get(details.requestId);
        pendingRequests.delete(details.requestId);

        if (!mime) return;
        // Skip tiny MP4 bumper/pixel requests (< 150 KB when content-length is known)
        if (mime === "video/mp4" && contentLength > 0 && contentLength < 150000) {
          return;
        }

        enrichCookieAndEmit(
          details.url,
          mime,
          pending ? pending.headers : {},
          latestSubtitles
        );
      },
      { urls: ["<all_urls>"], types: ["media", "xmlhttprequest", "other"] },
      ["responseHeaders"]
    );

    browser.webRequest.onErrorOccurred.addListener(
      (details) => {
        if (details && details.requestId) {
          pendingRequests.delete(details.requestId);
        }
      },
      { urls: ["<all_urls>"] }
    );
  }

  connectNativePort();
})();
