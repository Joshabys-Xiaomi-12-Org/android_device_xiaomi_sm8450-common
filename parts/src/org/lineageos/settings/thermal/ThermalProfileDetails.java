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

import java.util.Collections;
import java.util.List;

/**
 * Dynamically parsed thermal mitigation parameters for a single Xiaomi
 * mi_thermald profile (.conf file), combined with live hardware capabilities
 * (CPU cluster max frequencies, GPU OPP table, cooling device max states).
 */
public final class ThermalProfileDetails {

    public static final class Step {
        public final String tempLabel;
        public final int value;

        public Step(String tempLabel, int value) {
            this.tempLabel = tempLabel;
            this.value = value;
        }
    }

    public static final class CpuClusterLimit {
        public final int policyId;
        public final int hwMaxMhz;
        public final List<Step> steps; // value = MHz

        public CpuClusterLimit(int policyId, int hwMaxMhz, List<Step> steps) {
            this.policyId = policyId;
            this.hwMaxMhz = hwMaxMhz;
            this.steps = Collections.unmodifiableList(steps);
        }
    }

    public static final class GpuStep {
        public final String tempLabel;
        public final int level;
        public final int freqMhz; // -1 if unavailable

        public GpuStep(String tempLabel, int level, int freqMhz) {
            this.tempLabel = tempLabel;
            this.level = level;
            this.freqMhz = freqMhz;
        }
    }

    public static final class HotplugLimit {
        public final String tempLabel;
        public final List<String> cores;

        public HotplugLimit(String tempLabel, List<String> cores) {
            this.tempLabel = tempLabel;
            this.cores = Collections.unmodifiableList(cores);
        }
    }

    public final String configFile;
    public final boolean isModified;
    public final String boardSensor;
    public final List<CpuClusterLimit> cpuClusters;
    public final List<GpuStep> gpuSteps;
    public final int gpuMaxLevel;
    public final int gpuMaxMhz;
    public final HotplugLimit hotplug;
    public final List<Step> brightnessSteps; // value = percentage 0..100
    public final String hbmDisableTemp;
    public final String wiredChargeStartTemp;
    public final String wiredChargeEndTemp;
    public final String wirelessChargeStartTemp;
    public final String wirelessChargeEndTemp;
    public final String modem5gFallbackTemp;

    public ThermalProfileDetails(
            String configFile,
            boolean isModified,
            String boardSensor,
            List<CpuClusterLimit> cpuClusters,
            List<GpuStep> gpuSteps,
            int gpuMaxLevel,
            int gpuMaxMhz,
            HotplugLimit hotplug,
            List<Step> brightnessSteps,
            String hbmDisableTemp,
            String wiredChargeStartTemp,
            String wiredChargeEndTemp,
            String wirelessChargeStartTemp,
            String wirelessChargeEndTemp,
            String modem5gFallbackTemp) {
        this.configFile = configFile;
        this.isModified = isModified;
        this.boardSensor = boardSensor;
        this.cpuClusters = Collections.unmodifiableList(cpuClusters);
        this.gpuSteps = Collections.unmodifiableList(gpuSteps);
        this.gpuMaxLevel = gpuMaxLevel;
        this.gpuMaxMhz = gpuMaxMhz;
        this.hotplug = hotplug;
        this.brightnessSteps = Collections.unmodifiableList(brightnessSteps);
        this.hbmDisableTemp = hbmDisableTemp;
        this.wiredChargeStartTemp = wiredChargeStartTemp;
        this.wiredChargeEndTemp = wiredChargeEndTemp;
        this.wirelessChargeStartTemp = wirelessChargeStartTemp;
        this.wirelessChargeEndTemp = wirelessChargeEndTemp;
        this.modem5gFallbackTemp = modem5gFallbackTemp;
    }
}
