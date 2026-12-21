/*
 * SafeRoom
 * Copyright (c) 2026 Reda. All rights reserved.
 * Proprietary software. Copying, redistribution or reuse is prohibited
 * without prior written permission. See LICENSE.
 */
package fr.reda.detecteurcamera;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.*;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.os.Debug;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    static final int BG = 0xFF07111F, CARD = 0xFF12233D, CARD2 = 0xFF0D1B30,
            TEAL = 0xFF2DD4BF, BLUE = 0xFF38BDF8, GOLD = 0xFFF6C453,
            TXT = 0xFFF8FAFC, MUT = 0xFFA8BCD4, RED = 0xFFFB7185,
            ORANGE = 0xFFFBBF24, GREEN = 0xFF34D399;
    int currentTab = 0;
    final List<Button> tabButtons = new ArrayList<>();
    LinearLayout content;
    TextView status;
    // Camera2
    TextureView preview;
    CameraDevice camDevice;
    CameraCaptureSession camSession;
    HandlerThread camThread;
    Handler camHandler;
    boolean torchOn = false, useFront = false;
    String backCamId, frontCamId;
    // Scan
    final Map<String, Device> devices = new ConcurrentHashMap<>();
    volatile boolean scanning = false;
    NsdManager nsd;
    final List<NsdManager.DiscoveryListener> listeners = new ArrayList<>();

    static class Device {
        String ip, name = "", mac = "", vendor = "", source = "";
        Set<Integer> ports = ConcurrentHashMap.newKeySet();
        int score = 0;
        String reasons = "";
    }

    @Override protected void attachBaseContext(Context base) {
        SharedPreferences prefs = base.getSharedPreferences("saferoom", MODE_PRIVATE);
        String lang = prefs.getString("lang", "fr");
        Locale locale = new Locale(lang);
        Locale.setDefault(locale);
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLocale(locale);
        config.setLayoutDirection(locale);
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    GradientDrawable rounded(int[] colors, float radius, int strokeColor, int strokeWidth) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        g.setCornerRadius(dp((int) radius));
        if (strokeWidth > 0) g.setStroke(dp(strokeWidth), strokeColor);
        return g;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Basic integrity / anti-tamper check: refuse debuggable or
        // debugger-attached builds. This raises the bar; it is not absolute.
        boolean debuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (debuggable || Debug.isDebuggerConnected()) { finish(); return; }
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(rounded(new int[]{0xFF07111F, 0xFF0B2138, 0xFF062A2A}, 0, 0, 0));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(18), dp(20), dp(6));
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_launcher);
        logo.setContentDescription(getString(R.string.app_name));
        header.addView(logo, new LinearLayout.LayoutParams(dp(58), dp(58)));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(14), 0, 0, 0);
        TextView title = tv(getString(R.string.app_name), 30, TXT, true);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setLetterSpacing(0.02f);
        titles.addView(title);
        TextView sub = tv(getString(R.string.tagline), 14, MUT, false);
        sub.setLineSpacing(0, 1.15f);
        titles.addView(sub);
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(header);

        LinearLayout langRow = new LinearLayout(this);
        langRow.setOrientation(LinearLayout.HORIZONTAL);
        langRow.setGravity(Gravity.CENTER_VERTICAL);
        langRow.setPadding(dp(20), dp(8), dp(20), dp(8));
        TextView langLabel = tv(getString(R.string.language), 13, MUT, true);
        langRow.addView(langLabel);
        String current = getSharedPreferences("saferoom", MODE_PRIVATE).getString("lang", "fr");
        String[][] langs = {{"fr", "Français"}, {"en", "English"}, {"ar", "العربية"}};
        for (String[] lang : langs) {
            Button btn = new Button(this);
            btn.setText(lang[1]);
            btn.setTextSize(13);
            btn.setAllCaps(false);
            boolean selected = lang[0].equals(current);
            btn.setTextColor(selected ? 0xFF04211D : TXT);
            btn.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
            btn.setBackground(selected
                ? rounded(new int[]{TEAL, BLUE}, 18, 0, 0)
                : rounded(new int[]{CARD, CARD2}, 18, 0xFF24415F, 1));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1);
            lp.setMargins(dp(4), 0, dp(4), 0);
            btn.setLayoutParams(lp);
            btn.setOnClickListener(v -> {
                getSharedPreferences("saferoom", MODE_PRIVATE).edit().putString("lang", lang[0]).apply();
                recreate();
            });
            langRow.addView(btn);
        }
        root.addView(langRow);

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(16), dp(4), dp(16), dp(10));
        int[] names = {R.string.tab_wifi, R.string.tab_lens, R.string.tab_infra,
                R.string.tab_checklist, R.string.tab_info};
        String[] icons = {"📡 ", "🔦 ", "🌙 ", "✅ ", "💡 "};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            Button btn = new Button(this);
            btn.setText(icons[i] + getString(names[i]));
            btn.setTextSize(13);
            btn.setAllCaps(false);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, dp(46));
            lp.setMargins(dp(4), 0, dp(4), 0);
            btn.setLayoutParams(lp);
            btn.setPadding(dp(16), 0, dp(16), 0);
            btn.setOnClickListener(v -> show(idx));
            tabButtons.add(btn);
            tabs.addView(btn);
        }
        tabScroll.addView(tabs);
        root.addView(tabScroll);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(8), dp(18), dp(36));
        sv.addView(content);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        // AdMob-ready banner slot: intentionally empty until Reda creates his
        // AdMob account and adds his own ad unit ID. No fake ad is shown.
        FrameLayout adBannerSlot = new FrameLayout(this);
        adBannerSlot.setId(View.generateViewId());
        adBannerSlot.setContentDescription("AdMob banner slot");
        root.addView(adBannerSlot, new LinearLayout.LayoutParams(-1, 0));
        setContentView(root);
        show(0);
    }

    void styleTabs() {
        for (int i = 0; i < tabButtons.size(); i++) {
            Button btn = tabButtons.get(i);
            boolean selected = i == currentTab;
            btn.setTextColor(selected ? 0xFF04211D : TXT);
            btn.setTypeface(Typeface.create("sans-serif-medium", selected ? Typeface.BOLD : Typeface.NORMAL));
            btn.setBackground(selected
                ? rounded(new int[]{TEAL, 0xFF22D3EE}, 20, 0, 0)
                : rounded(new int[]{0xFF142A47, 0xFF0D1B30}, 20, 0xFF24415F, 1));
            btn.setElevation(selected ? dp(4) : 0);
        }
    }

    TextView tv(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif",
                bold ? Typeface.BOLD : Typeface.NORMAL));
        t.setLineSpacing(0, 1.18f);
        return t;
    }
    Button bigBtn(String s) {
        Button b = new Button(this);
        b.setText(s); b.setTextSize(16); b.setTextColor(0xFF04211D);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setBackground(rounded(new int[]{TEAL, BLUE}, 18, 0, 0));
        b.setElevation(dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
        lp.setMargins(0, dp(10), 0, dp(10)); b.setLayoutParams(lp);
        return b;
    }
    TextView card(String s, int color) {
        TextView t = tv(s, 15, color, false);
        t.setBackground(rounded(new int[]{0xFF142A47, CARD2}, 20, 0xFF24415F, 1));
        t.setPadding(dp(18), dp(16), dp(18), dp(16));
        t.setElevation(dp(2));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6)); t.setLayoutParams(lp);
        return t;
    }

    void show(int idx) {
        currentTab = idx;
        styleTabs();
        closeCamera();
        content.removeAllViews();
        if (idx == 0) screenScan();
        else if (idx == 1) screenCamera(false);
        else if (idx == 2) screenCamera(true);
        else if (idx == 3) screenChecklist();
        else screenInfos();
    }

    // ---------- SCANNER ----------
    void screenScan() {
        content.addView(tv(getString(R.string.scan_title), 22, TXT, true));
        content.addView(card(getString(R.string.scan_intro), MUT));
        Button b = bigBtn(getString(scanning ? R.string.scan_running : R.string.scan_start));
        content.addView(b);
        status = tv("", 14, MUT, false);
        content.addView(status);
        LinearLayout results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        content.addView(results);
        renderDevices(results);
        b.setOnClickListener(v -> { if (!scanning) startScan(b, results); });
    }

    void renderDevices(LinearLayout results) {
        results.removeAllViews();
        List<Device> list = new ArrayList<>(devices.values());
        list.sort((a, c) -> c.score - a.score);
        if (list.isEmpty()) {
            results.addView(card(getString(R.string.no_device), MUT));
            return;
        }
        for (Device d : list) {
            String level = getString(d.score >= 50 ? R.string.suspect : d.score >= 25 ? R.string.check_device : R.string.normal);
            int col = d.score >= 50 ? RED : d.score >= 25 ? ORANGE : GREEN;
            StringBuilder s = new StringBuilder();
            s.append(level).append("  (").append(getString(R.string.score, d.score)).append(")\n");
            s.append(d.name.isEmpty() ? getString(R.string.unknown_device) : d.name).append("\n");
            s.append(getString(R.string.ip, d.ip));
            if (!d.mac.isEmpty()) s.append("\n").append(getString(R.string.mac, d.mac));
            if (!d.vendor.isEmpty()) s.append("\n").append(getString(R.string.vendor, d.vendor));
            if (!d.ports.isEmpty()) s.append("\n").append(getString(R.string.open_ports, new TreeSet<>(d.ports).toString()));
            if (!d.reasons.isEmpty()) s.append("\n").append(getString(R.string.clues, d.reasons));
            if (!d.source.isEmpty()) s.append("\n").append(getString(R.string.seen_via, d.source));
            results.addView(card(s.toString(), col));
        }
    }

    String localIp() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            LinkProperties lp = cm.getLinkProperties(n);
            if (lp != null) for (LinkAddress la : lp.getLinkAddresses()) {
                InetAddress a = la.getAddress();
                if (a instanceof Inet4Address && !a.isLoopbackAddress()) return a.getHostAddress();
            }
        } catch (Exception ignored) {}
        return null;
    }

    Device dev(String ip, String source) {
        Device d = devices.computeIfAbsent(ip, k -> { Device x = new Device(); x.ip = k; return x; });
        if (!d.source.contains(source)) d.source += (d.source.isEmpty() ? "" : ", ") + source;
        return d;
    }

    void startScan(Button btn, LinearLayout results) {
        String ip = localIp();
        if (ip == null) { status.setText(getString(R.string.no_wifi)); return; }
        scanning = true; devices.clear();
        btn.setText(getString(R.string.scan_running));
        String prefix = ip.substring(0, ip.lastIndexOf('.') + 1);
        status.setText(getString(R.string.scan_status_start, ip, prefix));
        readArp();
        startSsdp();
        startMdns();
        int[] camPorts = {554, 8554, 80, 8080, 443, 8000, 37777, 34567, 8899, 10554};
        ExecutorService pool = Executors.newFixedThreadPool(48);
        AtomicInteger done = new AtomicInteger();
        for (int i = 1; i < 255; i++) {
            final String host = prefix + i;
            pool.execute(() -> {
                try {
                    boolean alive = false;
                    try { alive = InetAddress.getByName(host).isReachable(350); } catch (Exception ignored) {}
                    Set<Integer> open = new HashSet<>();
                    for (int p : camPorts) {
                        try (Socket s = new Socket()) {
                            s.connect(new InetSocketAddress(host, p), 220);
                            open.add(p); alive = true;
                        } catch (Exception ignored) {}
                    }
                    if (alive && !host.equals(ip)) {
                        Device d = dev(host, open.isEmpty() ? "ping" : "ports");
                        d.ports.addAll(open);
                        try {
                            String hn = InetAddress.getByName(host).getCanonicalHostName();
                            if (!hn.equals(host) && d.name.isEmpty()) d.name = hn;
                        } catch (Exception ignored) {}
                        score(d);
                    }
                } finally {
                    int n = done.incrementAndGet();
                    if (n % 32 == 0 || n == 254) runOnUiThread(() -> {
                        status.setText(getString(R.string.scan_progress, n, devices.size()));
                        renderDevices(results);
                    });
                    if (n == 254) {
                        pool.shutdown();
                        runOnUiThread(() -> {
                            scanning = false;
                            btn.setText(getString(R.string.scan_again));
                            long suspect = devices.values().stream().filter(d -> d.score >= 50).count();
                            status.setText(getString(R.string.scan_done, devices.size(), (int) suspect));
                            renderDevices(results);
                        });
                    }
                }
            });
        }
    }

    void readArp() {
        try (BufferedReader r = new BufferedReader(new FileReader("/proc/net/arp"))) {
            String line; r.readLine();
            while ((line = r.readLine()) != null) {
                String[] f = line.trim().split("\\s+");
                if (f.length >= 4 && f[3].contains(":") && !f[3].equals("00:00:00:00:00:00")) {
                    Device d = dev(f[0], "ARP");
                    d.mac = f[3].toUpperCase();
                    d.vendor = vendorOf(d.mac);
                    score(d);
                }
            }
        } catch (Exception ignored) { /* Android récent restreint ARP : normal */ }
    }

    String vendorOf(String mac) {
        String oui = mac.replace(":", "").substring(0, Math.min(6, mac.replace(":", "").length()));
        Map<String, String> m = new HashMap<>();
        m.put("44D9E7", "Hikvision " + getString(R.string.cameras_word) + ""); m.put("BCAD28", "Hikvision " + getString(R.string.cameras_word) + "");
        m.put("C056E3", "Hikvision " + getString(R.string.cameras_word) + ""); m.put("4CBD8F", "Dahua " + getString(R.string.cameras_word) + "");
        m.put("3CEF8C", "Dahua " + getString(R.string.cameras_word) + ""); m.put("001BFE", "Axis " + getString(R.string.cameras_word) + "");
        m.put("ACCC8E", "Axis " + getString(R.string.cameras_word) + ""); m.put("EC71DB", "Reolink " + getString(R.string.cameras_word) + "");
        m.put("B0C554", "TP-Link / Tapo"); m.put("50C7BF", "TP-Link / Tapo");
        m.put("640980", "Xiaomi"); m.put("34CE00", "Xiaomi");
        m.put("D4F5EF", "Ring (Amazon)"); m.put("FC65DE", "Amazon");
        m.put("F4F5D8", "Google"); m.put("A47733", "Google");
        m.put("B827EB", "Raspberry Pi"); m.put("DCA632", "Raspberry Pi");
        m.put("001A11", "Google"); m.put("3C5AB4", "Google");
        String v = m.get(oui);
        return v == null ? "" : v;
    }

    void score(Device d) {
        int s = 0; List<String> why = new ArrayList<>();
        if (d.ports.contains(554) || d.ports.contains(8554) || d.ports.contains(10554)) { s += 45; why.add(getString(R.string.reason_rtsp)); }
        if (d.ports.contains(37777) || d.ports.contains(34567) || d.ports.contains(8899)) { s += 35; why.add(getString(R.string.reason_dvr)); }
        if (d.ports.contains(8000)) { s += 20; why.add(getString(R.string.reason_8000)); }
        if (d.ports.contains(80) || d.ports.contains(8080)) { s += 10; why.add(getString(R.string.reason_web)); }
        String hay = (d.name + " " + d.vendor).toLowerCase();
        if (hay.contains("cam") || hay.contains("ipcam") || hay.contains("hikvision")
                || hay.contains("dahua") || hay.contains("reolink") || hay.contains("axis")
                || hay.contains("tapo") || hay.contains("ring")) { s += 35; why.add(getString(R.string.reason_vendor)); }
        if (d.source.contains("mDNS") && hay.contains("rtsp")) { s += 30; why.add(getString(R.string.reason_mdns)); }
        d.score = Math.min(100, s);
        d.reasons = String.join(", ", why);
    }

    void startSsdp() {
        new Thread(() -> {
            WifiManager.MulticastLock lock = null;
            try {
                WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
                lock = wm.createMulticastLock("ssdp"); lock.acquire();
                String msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n"
                    + "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n";
                DatagramSocket sock = new DatagramSocket();
                sock.setSoTimeout(3500);
                byte[] buf = msg.getBytes();
                sock.send(new DatagramPacket(buf, buf.length,
                    InetAddress.getByName("239.255.255.250"), 1900));
                byte[] rb = new byte[4096];
                long end = System.currentTimeMillis() + 3500;
                while (System.currentTimeMillis() < end) {
                    DatagramPacket p = new DatagramPacket(rb, rb.length);
                    try { sock.receive(p); } catch (SocketTimeoutException e) { break; }
                    String resp = new String(p.getData(), 0, p.getLength());
                    Device d = dev(p.getAddress().getHostAddress(), "SSDP/UPnP");
                    for (String line : resp.split("\r\n")) {
                        String low = line.toLowerCase();
                        if (low.startsWith("server:") && d.name.isEmpty())
                            d.name = line.substring(7).trim();
                        if (low.contains("camera") || low.contains("ipcam") || low.contains("onvif"))
                            d.name = (d.name + " " + getString(R.string.camera_tag)).trim();
                    }
                    score(d);
                }
                sock.close();
            } catch (Exception ignored) {
            } finally { if (lock != null && lock.isHeld()) lock.release(); }
        }).start();
    }

    void startMdns() {
        try {
            nsd = (NsdManager) getSystemService(NSD_SERVICE);
            String[] types = {"_http._tcp", "_rtsp._tcp", "_airplay._tcp", "_googlecast._tcp", "_hap._tcp"};
            for (String type : types) {
                NsdManager.DiscoveryListener l = new NsdManager.DiscoveryListener() {
                    public void onDiscoveryStarted(String t) {}
                    public void onDiscoveryStopped(String t) {}
                    public void onStartDiscoveryFailed(String t, int e) {}
                    public void onStopDiscoveryFailed(String t, int e) {}
                    public void onServiceLost(NsdServiceInfo s) {}
                    public void onServiceFound(NsdServiceInfo s) {
                        nsd.resolveService(s, new NsdManager.ResolveListener() {
                            public void onResolveFailed(NsdServiceInfo si, int e) {}
                            public void onServiceResolved(NsdServiceInfo si) {
                                if (si.getHost() == null) return;
                                Device d = dev(si.getHost().getHostAddress(), "mDNS");
                                if (d.name.isEmpty()) d.name = si.getServiceName();
                                d.ports.add(si.getPort());
                                if (si.getServiceType().contains("rtsp")) d.name += " [rtsp]";
                                score(d);
                            }
                        });
                    }
                };
                listeners.add(l);
                nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, l);
            }
            new Handler().postDelayed(() -> {
                for (NsdManager.DiscoveryListener l : listeners)
                    try { nsd.stopServiceDiscovery(l); } catch (Exception ignored) {}
                listeners.clear();
            }, 12000);
        } catch (Exception ignored) {}
    }

    // ---------- CAMÉRA : LENTILLE + INFRAROUGE ----------
    void screenCamera(boolean infra) {
        content.addView(tv(getString(infra ? R.string.infra_title : R.string.lens_title), 22, TXT, true));
        content.addView(card(getString(infra ? R.string.infra_guide : R.string.lens_guide), MUT));
        preview = new TextureView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(420));
        lp.setMargins(0, dp(10), 0, dp(6));
        preview.setBackground(rounded(new int[]{0xFF020617, 0xFF0F172A}, 20, 0xFF24415F, 1));
        preview.setClipToOutline(true);
        preview.setLayoutParams(lp);
        content.addView(preview);
        LinearLayout row = new LinearLayout(this);
        Button torch = bigBtn(getString(R.string.torch_off));
        Button flip = bigBtn(getString(R.string.flip_camera));
        row.addView(torch, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(flip, new LinearLayout.LayoutParams(0, -2, 1));
        content.addView(row);
        torch.setOnClickListener(v -> {
            torchOn = !torchOn;
            torch.setText(getString(torchOn ? R.string.torch_on : R.string.torch_off));
            applyTorch();
        });
        flip.setOnClickListener(v -> { useFront = !useFront; torchOn = false;
            torch.setText(getString(R.string.torch_off)); openCamera(); });
        if (!infra) { /* torche conseillée */ }
        preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { openCamera(); }
            public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) {}
            public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { closeCamera(); return true; }
            public void onSurfaceTextureUpdated(SurfaceTexture s) {}
        });
        if (preview.isAvailable()) openCamera();
    }

    void openCamera() {
        closeCamera();
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1); return;
        }
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            for (String id : cm.getCameraIdList()) {
                Integer facing = cm.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) backCamId = id;
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_FRONT) frontCamId = id;
            }
            String id = useFront && frontCamId != null ? frontCamId : backCamId;
            if (id == null) return;
            camThread = new HandlerThread("cam"); camThread.start();
            camHandler = new Handler(camThread.getLooper());
            cm.openCamera(id, new CameraDevice.StateCallback() {
                public void onOpened(CameraDevice d) {
                    camDevice = d;
                    try {
                        SurfaceTexture st = preview.getSurfaceTexture();
                        st.setDefaultBufferSize(1280, 720);
                        Surface surf = new Surface(st);
                        d.createCaptureSession(Collections.singletonList(surf),
                            new CameraCaptureSession.StateCallback() {
                                public void onConfigured(CameraCaptureSession s) {
                                    camSession = s; applyTorch();
                                }
                                public void onConfigureFailed(CameraCaptureSession s) {}
                            }, camHandler);
                    } catch (Exception e) { /* no logging in release */ }
                }
                public void onDisconnected(CameraDevice d) { d.close(); }
                public void onError(CameraDevice d, int e) { d.close(); }
            }, camHandler);
        } catch (Exception e) { /* no logging in release */ }
    }

    void applyTorch() {
        if (camDevice == null || camSession == null || preview == null
                || preview.getSurfaceTexture() == null) return;
        try {
            CaptureRequest.Builder b = camDevice.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            b.addTarget(new Surface(preview.getSurfaceTexture()));
            b.set(CaptureRequest.FLASH_MODE,
                torchOn ? CaptureRequest.FLASH_MODE_TORCH : CaptureRequest.FLASH_MODE_OFF);
            b.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            camSession.setRepeatingRequest(b.build(), null, camHandler);
        } catch (Exception e) { /* no logging in release */ }
    }

    void closeCamera() {
        try { if (camSession != null) camSession.close(); } catch (Exception ignored) {}
        try { if (camDevice != null) camDevice.close(); } catch (Exception ignored) {}
        camSession = null; camDevice = null; torchOn = false;
        if (camThread != null) { camThread.quitSafely(); camThread = null; }
    }

    @Override protected void onPause() { super.onPause(); closeCamera(); }

    // ---------- CHECKLIST ----------
    void screenChecklist() {
        content.addView(tv(getString(R.string.checklist_title), 22, TXT, true));
        content.addView(card(getString(R.string.checklist_intro), MUT));
        String[] items = getResources().getStringArray(R.array.checklist_items);
        TextView scoreTv = tv(getString(R.string.safety_score, 0, 0, items.length), 18, TEAL, true);
        scoreTv.setPadding(0, dp(10), 0, dp(4));
        content.addView(scoreTv);
        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(items.length);
        progress.setProgress(0);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, dp(12));
        plp.setMargins(0, dp(4), 0, dp(12));
        progress.setLayoutParams(plp);
        content.addView(progress);
        List<CheckBox> boxes = new ArrayList<>();
        for (String it : items) {
            CheckBox cb = new CheckBox(this);
            cb.setText(it); cb.setTextColor(TXT); cb.setTextSize(15);
            cb.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            cb.setButtonTintList(android.content.res.ColorStateList.valueOf(TEAL));
            cb.setBackground(rounded(new int[]{0xFF142A47, CARD2}, 18, 0xFF24415F, 1));
            cb.setPadding(dp(14), dp(14), dp(14), dp(14));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(0, dp(5), 0, dp(5)); cb.setLayoutParams(lp);
            cb.setOnCheckedChangeListener((v, checked) -> {
                long n = boxes.stream().filter(CheckBox::isChecked).count();
                int pct = (int) (n * 100 / boxes.size());
                progress.setProgress((int) n);
                scoreTv.setText(getString(R.string.safety_score, pct, (int) n, boxes.size())
                    + (pct == 100 ? getString(R.string.inspection_complete) : ""));
            });
            boxes.add(cb); content.addView(cb);
        }
        content.addView(card(getString(R.string.found_camera), RED));
    }

    // ---------- INFOS / IDÉES ----------
    void screenInfos() {
        content.addView(tv(getString(R.string.info_title), 22, TXT, true));
        content.addView(card(getString(R.string.info_limits), TXT));
        content.addView(card(getString(R.string.info_ideas), TEAL));
        content.addView(card(getString(R.string.info_footer), MUT));
    }

    // AdMob-ready interstitial hook: call only at a natural break (for example
    // after a completed scan) once Reda has his own AdMob ad unit ID.
    // Intentionally does nothing today: no real ad, no ad-network ID.
    void maybeShowInterstitialAd() {
        // TODO(AdMob): load/show interstitial here after Play Store setup.
    }
}
