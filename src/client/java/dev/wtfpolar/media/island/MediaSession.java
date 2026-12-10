package dev.wtfpolar.media.island;

import net.minecraft.client.MinecraftClient;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Base64;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class MediaSession {

    private static final String SCRIPT = """
            $ErrorActionPreference = 'SilentlyContinue'
            [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            $null = [System.Runtime.InteropServices.WindowsRuntime.WindowsRuntimeBufferExtensions]
            $asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
                $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
            function Await($WinRtTask, $ResultType) {
                $asTask = $asTaskGeneric.MakeGenericMethod($ResultType)
                $netTask = $asTask.Invoke($null, @($WinRtTask))
                $netTask.Wait(-1) | Out-Null
                $netTask.Result
            }
            [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null
            $manager = $null
            try {
                $manager = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
            } catch {}

            $coverPath = Join-Path $PSScriptRoot 'cover.png'
            $lastCoverKey = ''

            while ($true) {
                $sent = $false
                try {
                    if ($manager -ne $null) {
                        $session = $manager.GetCurrentSession()
                        if ($session -ne $null) {
                            $props = Await ($session.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
                            if ($props -ne $null -and $props.Title) {
                                $timeline = $session.GetTimelineProperties()
                                $playback = $session.GetPlaybackInfo()
                                $title = $props.Title.Replace("`t", " ")
                                $artist = if ($props.Artist) { $props.Artist.Replace("`t", " ") } else { "" }
                                $source = if ($session.SourceAppUserModelId) { $session.SourceAppUserModelId } else { "" }

                                $status = if ($playback) { $playback.PlaybackStatus } else { "Closed" }
                                $rate = if ($playback -and $playback.PlaybackRate) { $playback.PlaybackRate } else { 1.0 }

                                $dur = if ($timeline) { [int]$timeline.EndTime.TotalMilliseconds } else { 0 }
                                $basePos = if ($timeline) { $timeline.Position.TotalMilliseconds } else { 0 }

                                if ($status -eq 'Playing' -and $timeline -ne $null -and $timeline.LastUpdatedTime) {
                                    $delta = ([DateTimeOffset]::UtcNow - $timeline.LastUpdatedTime).TotalMilliseconds
                                    if ($delta -gt 0 -and $delta -lt 86400000) {
                                        $basePos = $basePos + ($delta * $rate)
                                    }
                                }
                                $pos = [int][Math]::Max(0, [Math]::Min($dur, $basePos))

                                $trackKey = "$artist|$title"
                                $hasCover = ""
                                if ($props.Thumbnail -ne $null -and $lastCoverKey -ne $trackKey) {
                                    try {
                                        $ref = Await ($props.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
                                        $size = [uint32]$ref.Size
                                        if ($size -gt 100) {
                                            $reader = [Windows.Storage.Streams.DataReader]::new($ref.GetInputStreamAt(0))
                                            Await ($reader.LoadAsync($size)) ([uint32]) | Out-Null
                                            $buffer = $reader.ReadBuffer($size)
                                            $bytes = [System.Runtime.InteropServices.WindowsRuntime.WindowsRuntimeBufferExtensions]::ToArray($buffer)
                                            if ($bytes.Length -gt 100 -and $bytes.Length -lt 6291456) {
                                                [System.IO.File]::WriteAllBytes($coverPath, $bytes)
                                                $cover64 = [Convert]::ToBase64String($bytes)
                                                [Console]::WriteLine("COVER`t$trackKey`t$cover64")
                                                [Console]::Out.Flush()
                                                $lastCoverKey = $trackKey
                                                $hasCover = "LOCAL"
                                            }
                                        }
                                    } catch {}
                                } elseif ($lastCoverKey -eq $trackKey) {
                                    $hasCover = "LOCAL"
                                }

                                Write-Output "TRACK`t$title`t$artist`t$source`t$pos`t$dur`t$status`t$hasCover"
                                [Console]::Out.Flush()
                                $sent = $true
                            }
                        }
                    }
                } catch {}

                if (-not $sent) {
                    try {
                        $proc = Get-Process spotify,aimp,foobar2000,vlc,yandexmusic,'VK Музыка',chrome,msedge,brave,firefox,opera -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle } | Select-Object -First 1
                        if ($proc -ne $null -and $proc.MainWindowTitle -and $proc.MainWindowTitle -ne $proc.ProcessName) {
                            $win = $proc.MainWindowTitle
                            $dash = $win.IndexOf(" - ")
                            $artist = if ($dash -gt 0) { $win.Substring(0, $dash).Trim() } else { "" }
                            $title = if ($dash -gt 0) { $win.Substring($dash + 3).Trim() } else { $win.Trim() }
                            $source = $proc.ProcessName
                            Write-Output "TRACK`t$title`t$artist`t$source`t0`t0`tPlaying`t"
                            [Console]::Out.Flush()
                            $sent = $true
                        }
                    } catch {}
                }

                if (-not $sent) {
                    Write-Output "IDLE"
                    [Console]::Out.Flush()
                }

                Start-Sleep -Milliseconds 300
            }
            """;

    private static final String CONTROL_SCRIPT = """
            $ErrorActionPreference = 'SilentlyContinue'
            Add-Type -AssemblyName System.Runtime.WindowsRuntime
            $asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
                $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
            function Await($operation, $type) {
                $netTask = $asTaskGeneric.MakeGenericMethod($type).Invoke($null, @($operation))
                $netTask.Wait(2500) | Out-Null
                if ($netTask.IsCompleted) { $netTask.Result }
            }
            [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime] | Out-Null
            $manager = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
            if ($manager -eq $null) { exit }
            $session = $manager.GetCurrentSession()
            if ($session -eq $null) { exit }
            $action = '__ACTION__'
            if ($action.StartsWith('SEEK:')) {
                $position = [long]::Parse($action.Substring(5)) * 10000L
                $operation = $session.TryChangePlaybackPositionAsync($position)
            } else {
                $operation = switch ($action) {
                'TOGGLE' { $session.TryTogglePlayPauseAsync() }
                'NEXT' { $session.TrySkipNextAsync() }
                'PREVIOUS' { $session.TrySkipPreviousAsync() }
                }
            }
            if ($operation -ne $null) { Await $operation ([bool]) | Out-Null }
            """;

    private static final ExecutorService CONTROL_WORKER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "Apple-MediaControls");
        thread.setDaemon(true);
        return thread;
    });

    private static volatile String title = "";
    private static volatile String artist = "";
    private static volatile String source = "";
    private static volatile boolean playing;
    private static volatile long durationMs;
    private static volatile boolean present;
    private static volatile String coverStatus = "";

    private static volatile long anchorPositionMs;
    private static volatile long anchorSystemTimeMs;
    private static volatile String previousTrackKey = "";

    private static Thread worker;
    private static volatile Process daemonProcess;
    private static volatile long lastKeepAlive;

    private MediaSession() {
    }

    public static void keepAlive() {
        lastKeepAlive = System.currentTimeMillis();
        ensureWorker();
    }

    public static boolean present() {
        return present;
    }

    public static String title() {
        return title;
    }

    public static String artist() {
        return artist;
    }

    public static String source() {
        return prettySource(source);
    }

    public static boolean playing() {
        return playing;
    }

    public static void togglePlayback() {
        sendControl("TOGGLE");
    }

    public static void nextTrack() {
        sendControl("NEXT");
    }

    public static void previousTrack() {
        sendControl("PREVIOUS");
    }

    public static void seekTo(long positionMs) {
        sendControl("SEEK:" + Math.max(0L, positionMs));
    }

    private static void sendControl(String action) {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows")) return;
        CONTROL_WORKER.execute(() -> {
            Process process = null;
            try {
                String script = CONTROL_SCRIPT.replace("__ACTION__", action);
                String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
                process = new ProcessBuilder("powershell.exe", "-NoLogo", "-NoProfile", "-NonInteractive",
                        "-WindowStyle", "Hidden", "-EncodedCommand", encoded)
                        .redirectError(ProcessBuilder.Redirect.DISCARD)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .start();
                if (!process.waitFor(4, TimeUnit.SECONDS)) process.destroyForcibly();
            } catch (Throwable ignored) {
                if (process != null) process.destroyForcibly();
            }
        });
    }

    public static long durationMs() {
        return durationMs;
    }

    public static File coverFile() {
        try {
            MinecraftClient mc = MinecraftClient.getInstance();
            File baseDir = mc != null && mc.runDirectory != null ? mc.runDirectory : new File(".");
            return new File(new File(baseDir, "apple"), "cover.png");
        } catch (Throwable ignored) {
            return new File("cover.png");
        }
    }

    public static boolean hasCurrentLocalCover(String requestedArtist, String requestedTitle) {
        if (!present || !"LOCAL".equalsIgnoreCase(coverStatus)) {
            return false;
        }
        String currentKey = (artist == null ? "" : artist.trim()) + "|" + (title == null ? "" : title.trim());
        String requestedKey = (requestedArtist == null ? "" : requestedArtist.trim()) + "|"
                + (requestedTitle == null ? "" : requestedTitle.trim());
        return currentKey.equalsIgnoreCase(requestedKey);
    }

    public static long positionMs() {
        if (!present) {
            return 0L;
        }
        long now = System.currentTimeMillis();
        long pos;
        if (playing) {
            pos = anchorPositionMs + (now - anchorSystemTimeMs);
        } else {
            pos = anchorPositionMs;
        }

        if (pos < 0L) pos = 0L;
        if (durationMs > 0L && pos > durationMs) pos = durationMs;
        return pos;
    }

    private static synchronized void ensureWorker() {
        if (worker != null && worker.isAlive()) {
            return;
        }
        worker = new Thread(MediaSession::runWorkerLoop, "Apple-MediaSession-Worker");
        worker.setDaemon(true);
        worker.start();
    }

    private static void runWorkerLoop() {
        while (true) {
            long now = System.currentTimeMillis();
            if (now - lastKeepAlive > 12000L) {
                stopDaemon();
                present = false;
                break;
            }

            try {
                ensureDaemonRunning();
                if (daemonProcess == null || !daemonProcess.isAlive()) {
                    Thread.sleep(600L);
                    continue;
                }

                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(daemonProcess.getInputStream(), StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    processLine(line);
                    if (System.currentTimeMillis() - lastKeepAlive > 12000L) {
                        break;
                    }
                }
            } catch (Throwable ex) {
                try {
                    Thread.sleep(1000L);
                } catch (InterruptedException ignored) {
                    break;
                }
            }
        }
        stopDaemon();
    }

    private static synchronized void ensureDaemonRunning() {
        if (daemonProcess != null && daemonProcess.isAlive()) {
            return;
        }
        try {
            File script = ensureScriptFile();
            ProcessBuilder builder = new ProcessBuilder(
                    "powershell", "-NoProfile", "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden", "-File", script.getAbsolutePath()
            );
            builder.redirectErrorStream(false);
            daemonProcess = builder.start();
        } catch (Throwable ex) {
            daemonProcess = null;
        }
    }

    private static synchronized void stopDaemon() {
        if (daemonProcess != null) {
            try {
                daemonProcess.destroyForcibly();
            } catch (Throwable ignored) {
            }
            daemonProcess = null;
        }
    }

    private static void processLine(String line) {
        if (line == null || line.isBlank()) return;
        line = line.trim();

        if (line.startsWith("COVER\t")) {
            String[] coverParts = line.split("\t", 3);
            if (coverParts.length == 3) {
                try {
                    byte[] coverBytes = Base64.getDecoder().decode(coverParts[2]);
                    if (coverBytes.length > 100 && coverBytes.length < 6 * 1024 * 1024) {
                        CoverArt.putDirect(coverParts[1], coverBytes);
                    }
                } catch (IllegalArgumentException ignored) {
                }
            }
            return;
        }

        if (line.equals("IDLE")) {
            present = false;
            title = "";
            artist = "";
            playing = false;
            return;
        }

        if (line.startsWith("TRACK\t")) {
            String[] parts = line.split("\t", -1);
            if (parts.length >= 7) {
                String newTitle = parts[1].trim();
                String newArtist = parts[2].trim();
                String newSource = parts[3].trim();
                long reportedPos = parseLongSafe(parts[4]);
                long reportedDur = parseLongSafe(parts[5]);
                boolean isPlaying = parts[6].trim().equalsIgnoreCase("Playing");
                String cover = parts.length > 7 ? parts[7].trim() : "";

                updateTrackState(newTitle, newArtist, newSource, reportedPos, reportedDur, isPlaying, cover);
            }
        }
    }

    private static synchronized void updateTrackState(
            String newTitle, String newArtist, String newSource,
            long reportedPos, long reportedDur, boolean isPlaying, String cover
    ) {
        long now = System.currentTimeMillis();
        String trackKey = (newArtist == null ? "" : newArtist.trim()) + "|" + newTitle.trim();
        boolean trackChanged = !trackKey.equalsIgnoreCase(previousTrackKey);

        title = newTitle;
        artist = newArtist;
        source = newSource;
        durationMs = reportedDur;
        playing = isPlaying;
        coverStatus = cover;
        present = !newTitle.isEmpty();

        if (trackChanged) {
            previousTrackKey = trackKey;
            anchorPositionMs = reportedPos;
            anchorSystemTimeMs = now;
            CoverTexture.invalidate();
            Lyrics.ensure(newArtist, newTitle, reportedDur);
            return;
        }

        if (!isPlaying) {
            anchorPositionMs = reportedPos;
            anchorSystemTimeMs = now;
            return;
        }

        long currentProjected = anchorPositionMs + (now - anchorSystemTimeMs);
        long drift = Math.abs(reportedPos - currentProjected);

        if (drift < 1200L) {
            long blended = (long) (currentProjected * 0.85 + reportedPos * 0.15);
            anchorPositionMs = blended;
            anchorSystemTimeMs = now;
        } else {
            anchorPositionMs = reportedPos;
            anchorSystemTimeMs = now;
        }
    }

    private static long parseLongSafe(String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static File ensureScriptFile() throws Exception {
        MinecraftClient mc = MinecraftClient.getInstance();
        File baseDir = mc != null && mc.runDirectory != null ? mc.runDirectory : new File(".");
        File folder = new File(baseDir, "apple");
        if (!folder.exists()) {
            folder.mkdirs();
        }
        File script = new File(folder, "media.ps1");
        String current = script.exists() ? Files.readString(script.toPath(), StandardCharsets.UTF_8) : "";
        if (!current.equals(SCRIPT)) {
            Files.writeString(script.toPath(), SCRIPT, StandardCharsets.UTF_8);
        }
        return script;
    }

    private static String prettySource(String id) {
        if (id == null || id.isEmpty()) {
            return "Музыка";
        }
        String lower = id.toLowerCase(Locale.ROOT);
        if (lower.contains("spotify")) return "Spotify";
        if (lower.contains("soundcloud")) return "SoundCloud";
        if (lower.contains("yandex") || lower.contains("music.yandex")) return "Яндекс Музыка";
        if (lower.contains("vk")) return "VK Музыка";
        if (lower.contains("deezer")) return "Deezer";
        if (lower.contains("tidal")) return "TIDAL";
        if (lower.contains("apple") || lower.contains("itunes")) return "Apple Music";
        if (lower.contains("youtube")) return "YouTube";
        if (lower.contains("chrome")) return "Google Chrome";
        if (lower.contains("msedge") || lower.contains("edge")) return "Microsoft Edge";
        if (lower.contains("firefox")) return "Firefox";
        if (lower.contains("opera")) return "Opera";
        if (lower.contains("brave")) return "Brave";
        if (lower.contains("aimp")) return "AIMP";
        if (lower.contains("foobar")) return "foobar2000";
        if (lower.contains("vlc")) return "VLC Media Player";
        int dot = id.indexOf('.');
        String name = dot > 0 ? id.substring(0, dot) : id;
        name = name.replace("exe", "").replace("!", "").trim();
        return name.isEmpty() ? "Музыка" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }
}
