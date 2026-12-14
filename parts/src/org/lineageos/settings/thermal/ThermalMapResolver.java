/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.thermal;

import android.content.Context;
import android.util.Log;

import org.lineageos.settings.thermaleditor.MiThermalCrypt;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dynamically resolves Xiaomi mi_thermald sconfig profile codes by decrypting
 * and parsing /vendor/etc/thermal-map.conf (or thermal-*-map.conf), so profile
 * codes and available profiles adapt automatically across Xiaomi devices.
 */
public final class ThermalMapResolver {

    private static final String TAG = "ThermalMapResolver";
    private static final String VENDOR_ETC = "/vendor/etc";
    private static final String CPUFREQ_DIR = "/sys/devices/system/cpu/cpufreq";
    private static final String THERMAL_CLASS_DIR = "/sys/class/thermal";
    private static final String[] GPU_FREQS_PATHS = {
            "/sys/class/kgsl/kgsl-3d0/gpu_available_frequencies",
            "/sys/class/kgsl/kgsl-3d0/devfreq/available_frequencies"
    };
    private static final Pattern ENTRY_PATTERN =
            Pattern.compile("^\\[(\\d+):([^\\]]+)\\]$");

    private static volatile ThermalMapResolver sInstance;
    private static volatile int[] sGpuFreqsMhz;
    private static volatile Map<Integer, Integer> sCpuPolicyMaxMhz;
    private static volatile int sBacklightCloneMaxState = -1;

    private final Map<Integer, String> mMapEntries;
    private final Map<String, ThermalProfileDetails> mDetailsCache = new ConcurrentHashMap<>();

    private final String mDefaultCode;
    private final String mBenchmarkCode;
    private final String mBrowserCode;
    private final String mCameraCode;
    private final String mDialerCode;
    private final String mGamingCode;
    private final String mStreamingCode;
    private final String mPerformanceCode;
    private final String mBatterySaverCode;

    // Optional profiles auto-detected from thermal-map.conf (null if unsupported)
    private final String mHeavyGamingCode;
    private final String mExtremeGamingCode;
    private final String mNavigationCode;
    private final String mVideoCallCode;
    private final String mVideoPlaybackCode;
    private final String m4kRecordingCode;
    private final String mArVrCode;
    private final String mCoolCode;

    private ThermalMapResolver() {
        mMapEntries = loadThermalMap();

        mDefaultCode = resolveCode("0", new String[]{"normal"}, false);
        mBenchmarkCode = resolveCode("10", new String[]{"nolimits", "benchmark"}, false);
        mBrowserCode = resolveCode("11", new String[]{"class0", "browser"}, false);
        mCameraCode = resolveCode("12", new String[]{"camera"}, false);
        mDialerCode = resolveCode("8", new String[]{"phone", "incall", "dialer"}, false);
        mGamingCode = resolveCode("13", new String[]{"tgame", "mgame", "game"}, false);
        mStreamingCode = resolveCode("14", new String[]{"youtube", "stream"}, false);
        mPerformanceCode = resolveCode("20", new String[]{"mgame", "nolimits", "per-normal"}, false);
        mBatterySaverCode = resolveCode("3", new String[]{"huanji", "powersave", "lowpower"}, false);

        mHeavyGamingCode = resolveOptional(new String[]{"mgame"}, false);
        mExtremeGamingCode = resolveOptional(new String[]{"yuanshen"}, false);
        mNavigationCode = resolveOptional(new String[]{"navigation"}, false);
        mVideoCallCode = resolveOptional(new String[]{"videochat"}, true);
        mVideoPlaybackCode = resolveOptional(new String[]{"-video.conf"}, false);
        m4kRecordingCode = resolveOptional(new String[]{"4k", "8k"}, false);
        mArVrCode = resolveOptional(new String[]{"arvr"}, false);
        mCoolCode = resolveOptional(new String[]{"huanji", "powersave", "lowpower"}, false);

        Log.i(TAG, "Resolved thermal sconfig codes (" + mMapEntries.size() + " map entries): "
                + "default=" + mDefaultCode
                + " benchmark=" + mBenchmarkCode
                + " browser=" + mBrowserCode
                + " camera=" + mCameraCode
                + " dialer=" + mDialerCode
                + " gaming=" + mGamingCode
                + " streaming=" + mStreamingCode
                + " heavyGaming=" + mHeavyGamingCode
                + " extremeGaming=" + mExtremeGamingCode
                + " navigation=" + mNavigationCode
                + " videoCall=" + mVideoCallCode
                + " videoPlayback=" + mVideoPlaybackCode
                + " 4k=" + m4kRecordingCode
                + " arvr=" + mArVrCode
                + " cool=" + mCoolCode);
    }

    public static ThermalMapResolver getInstance() {
        if (sInstance == null) {
            synchronized (ThermalMapResolver.class) {
                if (sInstance == null) {
                    sInstance = new ThermalMapResolver();
                }
            }
        }
        return sInstance;
    }

    public String getDefaultCode() {
        return mDefaultCode;
    }

    public String getPerformanceCode() {
        return mPerformanceCode;
    }

    public String getGamingCode() {
        return mGamingCode;
    }

    public String getBatterySaverCode() {
        return mBatterySaverCode;
    }

    public String getConfigFileForState(int state) {
        String codeStr = getCodeForState(state);
        if (codeStr == null) {
            return null;
        }
        try {
            int code = Integer.parseInt(codeStr);
            return mMapEntries.get(code);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * Clears the cached parsed details for a single thermal config file
     * (called after saving or resetting an override in MiThermalCrypt).
     */
    public void invalidateProfileDetails(String confName) {
        if (confName != null) {
            mDetailsCache.remove(confName);
        }
    }

    /**
     * Clears all cached parsed thermal profile details.
     */
    public void invalidateAllProfileDetails() {
        mDetailsCache.clear();
    }

    /**
     * Dynamically decrypts and parses the active Xiaomi thermal .conf
     * (using any modified override from Xiaomi Thermal Editor when present)
     * for the given profile state, combining it with live CPU/GPU/cooling
     * sysfs capabilities.
     */
    public ThermalProfileDetails getProfileDetails(Context context, int state) {
        String confName = getConfigFileForState(state);
        if (confName == null || confName.isEmpty()) {
            return null;
        }
        boolean modified = context != null && MiThermalCrypt.isModified(context, confName);
        ThermalProfileDetails cached = mDetailsCache.get(confName);
        if (cached != null && cached.isModified == modified) {
            return cached;
        }
        ThermalProfileDetails parsed = parseProfileDetails(context, confName);
        if (parsed != null) {
            mDetailsCache.put(confName, parsed);
        }
        return parsed;
    }

    private static ThermalProfileDetails parseProfileDetails(Context context, String confName) {
        String text;
        boolean isModified = false;
        try {
            if (context != null && MiThermalCrypt.isValidFileName(confName)) {
                MiThermalCrypt.DecryptedConfig cfg = MiThermalCrypt.loadConfig(context, confName);
                text = cfg.content;
                isModified = cfg.isModified;
            } else {
                File confFile = new File(VENDOR_ETC, confName);
                if (!confFile.isFile() || !confFile.canRead()) {
                    return null;
                }
                text = readAndDecrypt(confFile);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to read thermal details from " + confName, e);
            return null;
        }

        Map<Integer, Integer> hwCpuMax = getCpuPolicyMaxMhz();
        int[] gpuFreqs = getGpuFreqsMhz();
        int gpuMaxLevel = gpuFreqs.length > 0 ? gpuFreqs.length - 1 : 0;
        int gpuMaxMhz = gpuFreqs.length > 0 ? gpuFreqs[0] : 0;
        int blMaxState = getBacklightCloneMaxState();

        String boardSensor = null;
        Map<Integer, List<ThermalProfileDetails.Step>> cpuStepsMap = new TreeMap<>();
        for (Integer policyId : hwCpuMax.keySet()) {
            cpuStepsMap.put(policyId, new ArrayList<>());
        }
        List<ThermalProfileDetails.GpuStep> gpuSteps = new ArrayList<>();
        ThermalProfileDetails.HotplugLimit hotplug = null;
        List<ThermalProfileDetails.Step> brightnessSteps = new ArrayList<>();
        String hbmDisableTemp = null;
        String wiredStart = null, wiredEnd = null;
        String wirelessStart = null, wirelessEnd = null;
        String modem5gTemp = null;

        String[] lines = text.split("\\r?\\n");
        Map<String, String> kv = new HashMap<>();
        boolean inSection = false;

        for (int idx = 0; idx <= lines.length; idx++) {
            String raw = idx < lines.length ? lines[idx].trim() : "";
            boolean isHeader = idx == lines.length || (raw.startsWith("[") && raw.endsWith("]"));
            if (isHeader) {
                if (inSection) {
                    String sensor = kv.getOrDefault("sensor", "");
                    String device = kv.getOrDefault("device", "");
                    String trig = kv.getOrDefault("trig", "");
                    String target = kv.getOrDefault("target", "");
                    if (boardSensor == null && sensor.startsWith("VIRTUAL-SENSOR")) {
                        boardSensor = sensor;
                    }
                    if (!"BAT_SOC".equals(sensor) && !trig.isEmpty() && !target.isEmpty()) {
                        if (device.startsWith("cpu") && device.length() <= 5
                                && Character.isDigit(device.charAt(3))) {
                            try {
                                int policyId = Integer.parseInt(device.substring(3));
                                List<ThermalProfileDetails.Step> steps =
                                        parseMhzSteps(trig, target);
                                if (!steps.isEmpty()) {
                                    cpuStepsMap.put(policyId, steps);
                                }
                            } catch (NumberFormatException ignored) {
                                // Skip malformed cpu device name.
                            }
                        } else if ("gpu".equals(device)) {
                            gpuSteps = parseGpuSteps(trig, target, gpuFreqs);
                        } else if (device.contains("hotplug")) {
                            hotplug = parseHotplug(device, trig);
                        } else if ("backlight-clone".equals(device) || "lcd".equals(device)) {
                            brightnessSteps = parseBrightnessSteps(trig, target, blMaxState);
                        } else if ("thermal-hbm-disabled".equals(device)) {
                            hbmDisableTemp = firstTemp(trig);
                        } else if ("battery".equals(device)) {
                            String[] range = firstAndLastTemp(trig);
                            if (range != null) {
                                wiredStart = range[0];
                                wiredEnd = range[1];
                            }
                        } else if ("wireless_charge".equals(device)) {
                            String[] range = firstAndLastTemp(trig);
                            if (range != null) {
                                wirelessStart = range[0];
                                wirelessEnd = range[1];
                            }
                        } else if ("modem_limit".equals(device)) {
                            modem5gTemp = firstTemp(trig);
                        }
                    }
                }
                kv.clear();
                inSection = idx < lines.length;
                continue;
            }
            if (!inSection || raw.isEmpty() || raw.startsWith("#")) {
                continue;
            }
            String[] parts = raw.split("\\s+", 2);
            if (parts.length == 2) {
                kv.put(parts[0].trim(), parts[1].trim());
            }
        }

        List<ThermalProfileDetails.CpuClusterLimit> cpuClusters = new ArrayList<>();
        for (Map.Entry<Integer, List<ThermalProfileDetails.Step>> e : cpuStepsMap.entrySet()) {
            int policyId = e.getKey();
            int maxMhz = hwCpuMax.getOrDefault(policyId, 0);
            cpuClusters.add(new ThermalProfileDetails.CpuClusterLimit(
                    policyId, maxMhz, e.getValue()));
        }

        return new ThermalProfileDetails(
                confName,
                isModified,
                boardSensor != null ? boardSensor : "VIRTUAL-SENSOR0",
                cpuClusters,
                gpuSteps,
                gpuMaxLevel,
                gpuMaxMhz,
                hotplug,
                brightnessSteps,
                hbmDisableTemp,
                wiredStart,
                wiredEnd,
                wirelessStart,
                wirelessEnd,
                modem5gTemp);
    }

    private static List<ThermalProfileDetails.Step> parseMhzSteps(
            String trigStr, String targetStr) {
        String[] trigs = trigStr.split("\\s+");
        String[] targets = targetStr.split("\\s+");
        int count = Math.min(trigs.length, targets.length);
        List<ThermalProfileDetails.Step> result = new ArrayList<>();
        int lastMhz = -1;
        for (int i = 0; i < count; i++) {
            String temp = formatTemp(trigs[i]);
            if (temp == null) {
                continue;
            }
            try {
                int raw = Integer.parseInt(targets[i]);
                int mhz = raw > 10000 ? raw / 1000 : raw;
                if (mhz == lastMhz) {
                    continue;
                }
                lastMhz = mhz;
                result.add(new ThermalProfileDetails.Step(temp, mhz));
            } catch (NumberFormatException ignored) {
                // Skip malformed frequency.
            }
        }
        return result;
    }

    private static List<ThermalProfileDetails.GpuStep> parseGpuSteps(
            String trigStr, String targetStr, int[] gpuFreqs) {
        String[] trigs = trigStr.split("\\s+");
        String[] targets = targetStr.split("\\s+");
        int count = Math.min(trigs.length, targets.length);
        List<ThermalProfileDetails.GpuStep> result = new ArrayList<>();
        int lastLv = -1;
        for (int i = 0; i < count; i++) {
            String temp = formatTemp(trigs[i]);
            if (temp == null) {
                continue;
            }
            try {
                int lv = Integer.parseInt(targets[i]);
                if (lv == lastLv) {
                    continue;
                }
                lastLv = lv;
                int mhz = (lv >= 0 && lv < gpuFreqs.length) ? gpuFreqs[lv] : -1;
                result.add(new ThermalProfileDetails.GpuStep(temp, lv, mhz));
            } catch (NumberFormatException ignored) {
                // Skip malformed GPU level.
            }
        }
        return result;
    }

    private static ThermalProfileDetails.HotplugLimit parseHotplug(
            String device, String trigStr) {
        String temp = firstTemp(trigStr);
        if (temp == null) {
            return null;
        }
        List<String> cores = new ArrayList<>();
        for (String part : device.split("\\+")) {
            String p = part.trim();
            if (p.startsWith("hotplug_")) {
                p = p.substring("hotplug_".length());
            }
            if (!p.isEmpty()) {
                cores.add(p);
            }
        }
        return cores.isEmpty() ? null : new ThermalProfileDetails.HotplugLimit(temp, cores);
    }

    private static List<ThermalProfileDetails.Step> parseBrightnessSteps(
            String trigStr, String targetStr, int maxState) {
        String[] trigs = trigStr.split("\\s+");
        String[] targets = targetStr.split("\\s+");
        int count = Math.min(trigs.length, targets.length);
        int denom = maxState > 0 ? maxState : 200;
        List<ThermalProfileDetails.Step> result = new ArrayList<>();
        int lastPct = -1;
        for (int i = 0; i < count; i++) {
            String temp = formatTemp(trigs[i]);
            if (temp == null) {
                continue;
            }
            try {
                int raw = Integer.parseInt(targets[i]);
                int pct = Math.max(1, Math.min(100, Math.round((raw * 100f) / denom)));
                if (pct == lastPct) {
                    continue;
                }
                lastPct = pct;
                result.add(new ThermalProfileDetails.Step(temp, pct));
            } catch (NumberFormatException ignored) {
                // Skip malformed brightness value.
            }
        }
        return result;
    }

    private static String firstTemp(String trigStr) {
        String[] trigs = trigStr.split("\\s+");
        return trigs.length > 0 ? formatTemp(trigs[0]) : null;
    }

    private static String[] firstAndLastTemp(String trigStr) {
        String[] trigs = trigStr.split("\\s+");
        String first = null, last = null;
        for (String t : trigs) {
            String f = formatTemp(t);
            if (f != null) {
                if (first == null) {
                    first = f;
                }
                last = f;
            }
        }
        return first != null ? new String[]{first, last} : null;
    }

    private static String formatTemp(String milliC) {
        try {
            int mc = Integer.parseInt(milliC);
            if (mc % 1000 == 0) {
                return (mc / 1000) + "°C";
            }
            return String.format(Locale.US, "%.1f°C", mc / 1000.0);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Map<Integer, Integer> getCpuPolicyMaxMhz() {
        Map<Integer, Integer> cached = sCpuPolicyMaxMhz;
        if (cached != null) {
            return cached;
        }
        Map<Integer, Integer> result = new TreeMap<>();
        File dir = new File(CPUFREQ_DIR);
        File[] policies = dir.listFiles((d, name) -> name.startsWith("policy"));
        if (policies != null) {
            for (File p : policies) {
                try {
                    int id = Integer.parseInt(p.getName().substring("policy".length()));
                    String raw = readSmallSysfs(new File(p, "cpuinfo_max_freq"));
                    if (raw != null) {
                        int khz = Integer.parseInt(raw.trim());
                        result.put(id, khz / 1000);
                    }
                } catch (NumberFormatException ignored) {
                    // Skip invalid policy.
                }
            }
        }
        sCpuPolicyMaxMhz = result;
        return result;
    }

    private static int[] getGpuFreqsMhz() {
        int[] cached = sGpuFreqsMhz;
        if (cached != null) {
            return cached;
        }
        int[] parsed = loadGpuFreqsMhz();
        sGpuFreqsMhz = parsed;
        return parsed;
    }

    private static int[] loadGpuFreqsMhz() {
        for (String path : GPU_FREQS_PATHS) {
            String raw = readSmallSysfs(new File(path));
            if (raw == null || raw.trim().isEmpty()) {
                continue;
            }
            String[] tokens = raw.trim().split("\\s+");
            long[] hz = new long[tokens.length];
            int count = 0;
            for (String tok : tokens) {
                try {
                    long val = Long.parseLong(tok);
                    if (val > 0) {
                        hz[count++] = val;
                    }
                } catch (NumberFormatException ignored) {
                    // Skip non-numeric token.
                }
            }
            if (count == 0) {
                continue;
            }
            Arrays.sort(hz, 0, count);
            int[] mhzDesc = new int[count];
            for (int i = 0; i < count; i++) {
                long freq = hz[count - 1 - i];
                mhzDesc[i] = (int) (freq >= 1_000_000L ? (freq / 1_000_000L)
                        : (freq >= 1000L ? (freq / 1000L) : freq));
            }
            return mhzDesc;
        }
        return new int[0];
    }

    private static int getBacklightCloneMaxState() {
        if (sBacklightCloneMaxState > 0) {
            return sBacklightCloneMaxState;
        }
        File dir = new File(THERMAL_CLASS_DIR);
        File[] cdevs = dir.listFiles((d, name) -> name.startsWith("cooling_device"));
        if (cdevs != null) {
            for (File c : cdevs) {
                String type = readSmallSysfs(new File(c, "type"));
                if (type != null && "brightness0-clone".equals(type.trim())) {
                    String max = readSmallSysfs(new File(c, "max_state"));
                    if (max != null) {
                        try {
                            int v = Integer.parseInt(max.trim());
                            if (v > 0) {
                                sBacklightCloneMaxState = v;
                                return v;
                            }
                        } catch (NumberFormatException ignored) {
                            // Fall through to default.
                        }
                    }
                }
            }
        }
        sBacklightCloneMaxState = 200;
        return 200;
    }

    private static String readSmallSysfs(File f) {
        if (!f.isFile() || !f.canRead()) {
            return null;
        }
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[4096];
            int n = fis.read(buf);
            if (n <= 0) {
                return null;
            }
            return new String(buf, 0, n, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    public String getCodeForState(int state) {
        return switch (state) {
            case ThermalUtils.STATE_BENCHMARK -> mBenchmarkCode;
            case ThermalUtils.STATE_BROWSER -> mBrowserCode;
            case ThermalUtils.STATE_CAMERA -> mCameraCode;
            case ThermalUtils.STATE_DIALER -> mDialerCode;
            case ThermalUtils.STATE_GAMING -> mGamingCode;
            case ThermalUtils.STATE_STREAMING -> mStreamingCode;
            case ThermalUtils.STATE_HEAVY_GAMING ->
                    mHeavyGamingCode != null ? mHeavyGamingCode : mGamingCode;
            case ThermalUtils.STATE_EXTREME_GAMING ->
                    mExtremeGamingCode != null ? mExtremeGamingCode : mGamingCode;
            case ThermalUtils.STATE_NAVIGATION ->
                    mNavigationCode != null ? mNavigationCode : mDefaultCode;
            case ThermalUtils.STATE_VIDEO_CALL ->
                    mVideoCallCode != null ? mVideoCallCode : mDefaultCode;
            case ThermalUtils.STATE_VIDEO_PLAYBACK ->
                    mVideoPlaybackCode != null ? mVideoPlaybackCode : mStreamingCode;
            case ThermalUtils.STATE_4K_RECORDING ->
                    m4kRecordingCode != null ? m4kRecordingCode : mCameraCode;
            case ThermalUtils.STATE_ARVR ->
                    mArVrCode != null ? mArVrCode : mGamingCode;
            case ThermalUtils.STATE_COOL ->
                    mCoolCode != null ? mCoolCode : mDefaultCode;
            default -> mDefaultCode;
        };
    }

    public boolean isProfileAvailable(int state) {
        return switch (state) {
            case ThermalUtils.STATE_DEFAULT,
                 ThermalUtils.STATE_BENCHMARK,
                 ThermalUtils.STATE_BROWSER,
                 ThermalUtils.STATE_CAMERA,
                 ThermalUtils.STATE_DIALER,
                 ThermalUtils.STATE_GAMING,
                 ThermalUtils.STATE_STREAMING -> true;
            case ThermalUtils.STATE_HEAVY_GAMING ->
                    mHeavyGamingCode != null && !mHeavyGamingCode.equals(mGamingCode);
            case ThermalUtils.STATE_EXTREME_GAMING -> mExtremeGamingCode != null;
            case ThermalUtils.STATE_NAVIGATION -> mNavigationCode != null;
            case ThermalUtils.STATE_VIDEO_CALL -> mVideoCallCode != null;
            case ThermalUtils.STATE_VIDEO_PLAYBACK -> mVideoPlaybackCode != null;
            case ThermalUtils.STATE_4K_RECORDING -> m4kRecordingCode != null;
            case ThermalUtils.STATE_ARVR -> mArVrCode != null;
            case ThermalUtils.STATE_COOL -> mCoolCode != null;
            default -> false;
        };
    }

    private String resolveCode(String fallback, String[] keywords, boolean allowVideoChat) {
        String match = resolveOptional(keywords, allowVideoChat);
        return match != null ? match : fallback;
    }

    private String resolveOptional(String[] keywords, boolean allowVideoChat) {
        if (mMapEntries.isEmpty()) {
            return null;
        }
        String match = findMatch(keywords, 30, allowVideoChat);
        if (match != null) {
            return match;
        }
        return findMatch(keywords, Integer.MAX_VALUE, allowVideoChat);
    }

    private String findMatch(String[] keywords, int maxCodeExclusive, boolean allowVideoChat) {
        for (String kw : keywords) {
            for (Map.Entry<Integer, String> entry : mMapEntries.entrySet()) {
                int code = entry.getKey();
                if (code >= maxCodeExclusive) {
                    continue;
                }
                String conf = entry.getValue().toLowerCase(Locale.ROOT);
                if (conf.contains("unfold") || conf.contains("iec")) {
                    continue;
                }
                if (!allowVideoChat && conf.contains("videochat")) {
                    continue;
                }
                if (conf.contains(kw)) {
                    return String.valueOf(code);
                }
            }
        }
        return null;
    }

    private static Map<Integer, String> loadThermalMap() {
        File mapFile = findThermalMapFile();
        if (mapFile == null) {
            Log.w(TAG, "No thermal-map.conf found in " + VENDOR_ETC + ", using fallback codes");
            return Collections.emptyMap();
        }
        try {
            String text = readAndDecrypt(mapFile);
            Map<Integer, String> result = new TreeMap<>();
            for (String rawLine : text.split("\\r?\\n")) {
                String line = rawLine.trim();
                if (line.isEmpty()) {
                    continue;
                }
                Matcher m = ENTRY_PATTERN.matcher(line);
                if (m.matches()) {
                    try {
                        int code = Integer.parseInt(m.group(1));
                        String conf = m.group(2).trim();
                        result.put(code, conf);
                    } catch (NumberFormatException ignored) {
                        // Skip malformed code.
                    }
                }
            }
            Log.i(TAG, "Loaded " + result.size() + " thermal map entries from " + mapFile.getName());
            return result;
        } catch (Exception e) {
            Log.w(TAG, "Failed to parse " + mapFile.getAbsolutePath() + ", using fallback codes", e);
            return Collections.emptyMap();
        }
    }

    private static File findThermalMapFile() {
        File primary = new File(VENDOR_ETC, "thermal-map.conf");
        if (primary.isFile() && primary.canRead()) {
            return primary;
        }
        File dir = new File(VENDOR_ETC);
        File[] candidates = dir.listFiles((d, name) ->
                name.startsWith("thermal-")
                        && name.endsWith("-map.conf")
                        && !name.contains("region"));
        if (candidates != null && candidates.length > 0) {
            Arrays.sort(candidates);
            return candidates[0];
        }
        return null;
    }

    private static String readAndDecrypt(File file) throws IOException, GeneralSecurityException {
        byte[] raw;
        try (FileInputStream fis = new FileInputStream(file)) {
            raw = new byte[(int) file.length()];
            int offset = 0;
            while (offset < raw.length) {
                int read = fis.read(raw, offset, raw.length - offset);
                if (read < 0) {
                    break;
                }
                offset += read;
            }
            if (offset != raw.length) {
                raw = Arrays.copyOf(raw, offset);
            }
        }
        if (looksLikePlainText(raw)) {
            return new String(raw, StandardCharsets.UTF_8);
        }
        return new String(MiThermalCrypt.decrypt(raw), StandardCharsets.UTF_8);
    }

    private static boolean looksLikePlainText(byte[] data) {
        if (data.length == 0) {
            return true;
        }
        int checkLen = Math.min(data.length, 256);
        int printable = 0;
        for (int i = 0; i < checkLen; i++) {
            int b = data[i] & 0xFF;
            if (b == 0x09 || b == 0x0A || b == 0x0D || (b >= 0x20 && b <= 0x7E)) {
                printable++;
            }
        }
        return printable >= (checkLen * 9) / 10;
    }
}
