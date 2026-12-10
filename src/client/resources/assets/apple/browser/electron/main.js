const { app, BrowserWindow, session } = require('electron');
const net = require('net');
const fs = require('fs');

app.commandLine.appendSwitch('disable-background-timer-throttling');
app.commandLine.appendSwitch('disable-renderer-backgrounding');
app.commandLine.appendSwitch('disable-backgrounding-occluded-windows');
app.commandLine.appendSwitch('disable-gpu-vsync');
app.commandLine.appendSwitch('ignore-gpu-blocklist');
app.commandLine.appendSwitch('enable-accelerated-video-decode');
app.commandLine.appendSwitch('autoplay-policy', 'no-user-gesture-required');

const userDataArg = process.argv.find(a => a.startsWith('--user-data-dir='));
if (userDataArg) {
    const dir = userDataArg.slice('--user-data-dir='.length);
    try { fs.mkdirSync(dir, { recursive: true }); } catch (_) {}
    app.setPath('userData', dir);
}

app.on('window-all-closed', (e) => {
    e.preventDefault();
});

const CHROME_UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36';
const MAGIC = 0x4D514252; // 'MQBR'
const MSG_FRAME = 1;
const MSG_EVENT = 2;

const tabs = new Map();
let activeSocket = null;
let parentPid = -1;

const pidArg = process.argv.find(a => a.startsWith('--parent-pid='));
if (pidArg) {
    parentPid = parseInt(pidArg.slice('--parent-pid='.length), 10) || -1;
}

if (parentPid > 0) {
    setInterval(() => {
        try {
            process.kill(parentPid, 0);
        } catch (_) {
            shutdownNow();
        }
    }, 3000).unref();
}

function shutdownNow() {
    for (const entry of tabs.values()) {
        try { if (!entry.win.isDestroyed()) entry.win.destroy(); } catch (_) {}
    }
    tabs.clear();
    try { if (activeSocket) activeSocket.destroy(); } catch (_) {}
    app.exit(0);
}

const HDR_BUF = Buffer.allocUnsafe(24);

function sendPacket(msgType, tabId, width, height, payloadBuf) {
    const sock = activeSocket;
    if (!sock || sock.destroyed || !sock.writable) return false;
    if (msgType === MSG_FRAME && sock.writableLength > 3 * 1024 * 1024) {
        return false; // tight backpressure: drop intermediate frame cleanly instead of queueing lag
    }
    HDR_BUF.writeInt32BE(MAGIC, 0);
    HDR_BUF.writeInt32BE(msgType | 0, 4);
    HDR_BUF.writeInt32BE(tabId | 0, 8);
    HDR_BUF.writeInt32BE(width | 0, 12);
    HDR_BUF.writeInt32BE(height | 0, 16);
    HDR_BUF.writeInt32BE(payloadBuf.length | 0, 20);
    sock.cork();
    try {
        sock.write(HDR_BUF);
        if (payloadBuf.length > 0) {
            sock.write(payloadBuf);
        }
    } finally {
        sock.uncork();
    }
    return true;
}

function sendEvent(tabId, obj) {
    const jsonBuf = Buffer.from(JSON.stringify(obj), 'utf8');
    sendPacket(MSG_EVENT, tabId, 0, 0, jsonBuf);
}

function pushTabState(tabId) {
    const entry = tabs.get(tabId);
    if (!entry || entry.win.isDestroyed()) return;
    const wc = entry.win.webContents;
    const hist = wc.navigationHistory;
    sendEvent(tabId, {
        event: 'state',
        url: wc.getURL() || entry.lastUrl || 'about:blank',
        title: wc.getTitle() || 'Browser',
        loading: wc.isLoading(),
        canGoBack: hist ? hist.canGoBack() : wc.canGoBack(),
        canGoForward: hist ? hist.canGoForward() : wc.canGoForward(),
        muted: wc.isAudioMuted()
    });
}

function openTab(tabId, url, w, h) {
    closeTab(tabId);
    const vw = Math.max(320, Math.min(1280, w | 0 || 880));
    const vh = Math.max(200, Math.min(720, h | 0 || 520));

    const win = new BrowserWindow({
        width: vw,
        height: vh,
        useContentSize: true,
        show: false,
        frame: false,
        transparent: false,
        backgroundColor: '#0b0e16',
        webPreferences: {
            offscreen: true,
            backgroundThrottling: false,
            contextIsolation: true,
            sandbox: true,
            spellcheck: false
        }
    });

    const wc = win.webContents;
    wc.setUserAgent(CHROME_UA);
    wc.setFrameRate(30);

    const entry = {
        win,
        suspended: false,
        videoVisible: true,
        lastUrl: url || 'https://www.google.com',
        lastFrameSentAt: 0
    };
    tabs.set(tabId, entry);

    wc.setWindowOpenHandler(({ url: nextUrl }) => {
        if (nextUrl && nextUrl.startsWith('http')) {
            wc.loadURL(nextUrl, { userAgent: CHROME_UA }).catch(() => {});
        }
        return { action: 'deny' };
    });

    wc.on('paint', (_event, _dirty, image) => {
        if (entry.suspended || entry.videoVisible === false || win.isDestroyed()) return;
        const now = Date.now();
        if (now - entry.lastFrameSentAt < 28) return;
        const size = image.getSize();
        if (size.width <= 0 || size.height <= 0) return;
        const bitmap = image.toBitmap();
        if (bitmap && bitmap.length === size.width * size.height * 4) {
            entry.lastFrameSentAt = now;
            sendPacket(MSG_FRAME, tabId, size.width, size.height, bitmap);
        }
    });

    wc.on('did-start-loading', () => pushTabState(tabId));
    wc.on('did-stop-loading', () => {
        pushTabState(tabId);
        wc.invalidate();
    });
    wc.on('did-finish-load', () => {
        pushTabState(tabId);
        preferYtHd(wc);
    });
    wc.on('did-navigate', (_e, navUrl) => {
        entry.lastUrl = navUrl;
        pushTabState(tabId);
    });
    wc.on('did-navigate-in-page', (_e, navUrl) => {
        entry.lastUrl = navUrl;
        pushTabState(tabId);
        preferYtHd(wc);
    });
    wc.on('page-title-updated', () => pushTabState(tabId));
    wc.on('did-fail-load', (_e, errorCode, errorDesc) => {
        if (errorCode === -3) return; // ERR_ABORTED on quick redirect
        sendEvent(tabId, { event: 'error', message: errorDesc || ('Load error ' + errorCode) });
        pushTabState(tabId);
    });

    if (url) {
        wc.loadURL(url, { userAgent: CHROME_UA }).catch(err => {
            sendEvent(tabId, { event: 'error', message: String(err && err.message || err) });
        });
    }
}

function preferYtHd(wc) {
    if (!wc || wc.isDestroyed()) return;
    try {
        const u = wc.getURL() || '';
        if (!u.includes('youtube.com')) return;
        wc.executeJavaScript(`(() => {
            try {
                const p = document.getElementById('movie_player');
                if (p && typeof p.setPlaybackQualityRange === 'function') {
                    p.setPlaybackQualityRange('hd1080', 'hd720');
                }
                if (p && typeof p.setPlaybackQuality === 'function') {
                    p.setPlaybackQuality('hd720');
                }
            } catch (_) {}
        })();`).catch(() => {});
    } catch (_) {}
}

function closeTab(tabId) {
    const entry = tabs.get(tabId);
    if (!entry) return;
    tabs.delete(tabId);
    try {
        if (!entry.win.isDestroyed()) {
            const wc = entry.win.webContents;
            if (wc && !wc.isDestroyed()) {
                try { wc.setAudioMuted(true); } catch (_) {}
                try {
                    wc.executeJavaScript(`document.querySelectorAll('video,audio').forEach(m=>{try{m.pause();m.muted=true;m.src='';}catch(_){}});`).catch(() => {});
                } catch (_) {}
                try { wc.loadURL('about:blank').catch(() => {}); } catch (_) {}
            }
            entry.win.destroy();
        }
    } catch (_) {}
}

function handleCommand(cmd) {
    if (!cmd || !cmd.op) return;
    const tabId = cmd.tabId | 0;
    const entry = tabs.get(tabId);
    const wc = entry && !entry.win.isDestroyed() ? entry.win.webContents : null;

    switch (cmd.op) {
        case 'open':
            openTab(tabId, cmd.url, cmd.w, cmd.h);
            break;
        case 'close':
            closeTab(tabId);
            break;
        case 'nav':
            if (wc && cmd.url) {
                entry.lastUrl = cmd.url;
                wc.loadURL(cmd.url, { userAgent: CHROME_UA }).catch(() => {});
            }
            break;
        case 'resize':
            if (entry && wc) {
                const nw = Math.max(320, Math.min(1280, cmd.w | 0));
                const nh = Math.max(200, Math.min(720, cmd.h | 0));
                entry.win.setContentSize(nw, nh);
                wc.invalidate();
            }
            break;
        case 'back':
            if (wc && (wc.navigationHistory ? wc.navigationHistory.canGoBack() : wc.canGoBack())) {
                wc.navigationHistory ? wc.navigationHistory.goBack() : wc.goBack();
            }
            break;
        case 'forward':
            if (wc && (wc.navigationHistory ? wc.navigationHistory.canGoForward() : wc.canGoForward())) {
                wc.navigationHistory ? wc.navigationHistory.goForward() : wc.goForward();
            }
            break;
        case 'reload':
            if (wc) wc.reload();
            break;
        case 'zoom':
            if (wc) {
                const z = Math.max(0.4, Math.min(2.5, Number(cmd.factor) || 1.0));
                wc.setZoomFactor(z);
                wc.invalidate();
            }
            break;
        case 'mute':
            if (wc) {
                entry.userMuted = !!cmd.muted;
                wc.setAudioMuted(!!cmd.muted);
                pushTabState(tabId);
            }
            break;
        case 'vis':
            if (entry && wc) {
                entry.videoVisible = !!cmd.visible;
                if (!entry.suspended) {
                    wc.setFrameRate(entry.videoVisible ? 30 : 1);
                    if (entry.videoVisible) wc.invalidate();
                }
            }
            break;
        case 'suspend':
            if (entry && wc) {
                entry.suspended = !!cmd.paused;
                wc.setFrameRate(entry.suspended ? 1 : (entry.videoVisible === false ? 1 : 30));
                if (entry.suspended) {
                    wc.setAudioMuted(true);
                    wc.executeJavaScript(`document.querySelectorAll('video,audio').forEach(m=>{try{m.pause();}catch(_){}});`).catch(() => {});
                } else {
                    wc.setAudioMuted(!!entry.userMuted);
                    if (entry.videoVisible !== false) wc.invalidate();
                }
            }
            break;
        case 'mouse':
            if (wc) {
                const x = Math.round(Number(cmd.x) || 0);
                const y = Math.round(Number(cmd.y) || 0);
                const t = cmd.type;
                if (t === 'mouseWheel') {
                    wc.sendInputEvent({
                        type: 'mouseWheel',
                        x, y,
                        deltaX: Math.round(Number(cmd.deltaX) || 0),
                        deltaY: Math.round(Number(cmd.deltaY) || 0),
                        canScroll: true
                    });
                } else {
                    const ev = { type: t, x, y };
                    if (cmd.button && cmd.button !== 'none') ev.button = cmd.button;
                    if (cmd.clickCount) ev.clickCount = cmd.clickCount | 0;
                    wc.sendInputEvent(ev);
                }
            }
            break;
        case 'key':
            if (wc && cmd.keyCode) {
                wc.sendInputEvent({
                    type: cmd.type || 'keyDown',
                    keyCode: String(cmd.keyCode)
                });
            }
            break;
        case 'text':
            if (wc && cmd.text) {
                wc.insertText(String(cmd.text));
            }
            break;
        case 'editCmd':
            if (wc && cmd.cmd) {
                switch (cmd.cmd) {
                    case 'selectAll': wc.selectAll(); break;
                    case 'copy': wc.copy(); break;
                    case 'cut': wc.cut(); break;
                    case 'paste': wc.paste(); break;
                    case 'undo': wc.undo(); break;
                }
            }
            break;
        case 'invalidate':
            if (wc) wc.invalidate();
            break;
        case 'mediaQuery':
            if (wc) {
                wc.executeJavaScript(`(() => {
                    const v = document.querySelector('video');
                    if (!v) return null;
                    return { t: Number(v.currentTime) || 0, p: !!v.paused };
                })();`).then(res => {
                    if (res) {
                        sendEvent(tabId, { event: 'media', timeSec: res.t, paused: res.p });
                    }
                }).catch(() => {});
            }
            break;
        case 'mediaSync':
            if (wc) {
                const tt = Number(cmd.timeSec) || 0;
                const paused = !!cmd.paused;
                wc.executeJavaScript(`(() => {
                    const v = document.querySelector('video');
                    if (!v) return;
                    if (Math.abs((v.currentTime || 0) - ${tt}) > 1.35) {
                        v.currentTime = ${tt};
                    }
                    if (${paused} && !v.paused) v.pause();
                    else if (!${paused} && v.paused) v.play().catch(() => {});
                })();`).catch(() => {});
            }
            break;
        case 'quit':
            shutdownNow();
            break;
    }
}

app.whenReady().then(() => {
    try {
        session.defaultSession.setUserAgent(CHROME_UA);
    } catch (_) {}

    const server = net.createServer((socket) => {
        if (activeSocket && !activeSocket.destroyed) {
            try { activeSocket.destroy(); } catch (_) {}
        }
        activeSocket = socket;
        socket.setNoDelay(true);

        let lineBuf = '';
        socket.on('data', (chunk) => {
            lineBuf += chunk.toString('utf8');
            let nl;
            while ((nl = lineBuf.indexOf('\n')) !== -1) {
                const line = lineBuf.slice(0, nl).trim();
                lineBuf = lineBuf.slice(nl + 1);
                if (line.length > 0) {
                    try { handleCommand(JSON.parse(line)); } catch (_) {}
                }
            }
        });

        socket.on('close', () => {
            if (activeSocket === socket) activeSocket = null;
        });
        socket.on('error', () => {});
    });

    server.listen(0, '127.0.0.1', () => {
        const addr = server.address();
        process.stdout.write(`MQ3_ELECTRON_PORT=${addr.port}\n`);
    });
});
