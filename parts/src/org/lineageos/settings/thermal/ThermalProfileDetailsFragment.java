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
import android.os.Bundle;

import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settingslib.widget.FooterPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

/**
 * Native Material 3 Expressive PreferenceFragment displaying the dynamically parsed
 * CPU, GPU, hotplug, display brightness/HBM, charging, and 5G thermal limits
 * for a Xiaomi mi_thermald profile.
 */
public class ThermalProfileDetailsFragment extends SettingsBasePreferenceFragment {

    private static final String ARG_PROFILE_STATE = "profile_state";

    public static ThermalProfileDetailsFragment newInstance(int state) {
        ThermalProfileDetailsFragment fragment = new ThermalProfileDetailsFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_PROFILE_STATE, state);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        Context context = requireContext();
        Bundle args = getArguments();
        int state = args != null
                ? args.getInt(ARG_PROFILE_STATE, ThermalUtils.STATE_DEFAULT)
                : ThermalUtils.STATE_DEFAULT;

        PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        ThermalProfileDetails details =
                ThermalMapResolver.getInstance().getProfileDetails(state);

        // 1) Overview section (Config file + Profile behavior)
        PreferenceCategory overviewCat = new PreferenceCategory(context);
        overviewCat.setTitle(R.string.thermal_details_section_overview);
        screen.addPreference(overviewCat);

        String configSummary;
        if (details == null) {
            configSummary = context.getString(R.string.thermal_details_unavailable);
        } else {
            String sensor = details.boardSensor != null && !details.boardSensor.isEmpty()
                    ? details.boardSensor
                    : "VIRTUAL-SENSOR0";
            configSummary = context.getString(
                    R.string.thermal_details_subtitle_format, details.configFile, sensor);
        }
        overviewCat.addPreference(createInfoPreference(context,
                context.getString(R.string.thermal_details_config_file_title),
                configSummary));
        overviewCat.addPreference(createInfoPreference(context,
                context.getString(R.string.thermal_details_behavior_title),
                context.getString(ThermalUtils.getProfileDescRes(state))));

        if (details != null) {
            // 2) CPU Limits section
            int clusterCount = details.cpuClusters.size();
            if (clusterCount > 0) {
                PreferenceCategory cpuCat = new PreferenceCategory(context);
                cpuCat.setTitle(R.string.thermal_details_section_cpu);
                screen.addPreference(cpuCat);

                for (int i = 0; i < clusterCount; i++) {
                    ThermalProfileDetails.CpuClusterLimit cluster = details.cpuClusters.get(i);
                    String role = getClusterRoleLabel(context, i, clusterCount);
                    String rowTitle = cluster.hwMaxMhz > 0
                            ? context.getString(R.string.thermal_details_cpu_title_with_max,
                                    cluster.policyId, role, cluster.hwMaxMhz)
                            : context.getString(R.string.thermal_details_cpu_title,
                                    cluster.policyId, role);

                    String rowBody;
                    if (cluster.steps.isEmpty()) {
                        rowBody = cluster.hwMaxMhz > 0
                                ? context.getString(R.string.thermal_details_cpu_unlimited_max,
                                        cluster.hwMaxMhz)
                                : context.getString(R.string.thermal_details_cpu_unlimited);
                    } else {
                        StringBuilder stepsSb = new StringBuilder();
                        for (int s = 0; s < cluster.steps.size(); s++) {
                            ThermalProfileDetails.Step step = cluster.steps.get(s);
                            if (s > 0) {
                                stepsSb.append(" · ");
                            }
                            stepsSb.append(step.tempLabel)
                                    .append(" → ")
                                    .append(step.value)
                                    .append(" MHz");
                        }
                        rowBody = context.getString(R.string.thermal_details_cpu_body,
                                stepsSb.toString());
                    }
                    cpuCat.addPreference(createInfoPreference(context, rowTitle, rowBody));
                }
            }

            // 3) GPU, Display & Protections section
            PreferenceCategory protCat = new PreferenceCategory(context);
            protCat.setTitle(R.string.thermal_details_section_protections);
            screen.addPreference(protCat);

            String gpuTitle = details.gpuMaxMhz > 0
                    ? context.getString(R.string.thermal_details_gpu_title_with_max,
                            details.gpuMaxMhz)
                    : context.getString(R.string.thermal_details_gpu_title);
            protCat.addPreference(createInfoPreference(
                    context, gpuTitle, buildGpuBody(context, details)));

            protCat.addPreference(createInfoPreference(
                    context,
                    context.getString(R.string.thermal_details_hotplug_title),
                    buildHotplugBody(context, details)));

            String brightnessBody = buildBrightnessBody(context, details);
            if (!brightnessBody.isEmpty()) {
                protCat.addPreference(createInfoPreference(
                        context,
                        context.getString(R.string.thermal_details_display_title),
                        brightnessBody));
            }

            String powerModemBody = buildChargingAndModemBody(context, details);
            if (!powerModemBody.isEmpty()) {
                protCat.addPreference(createInfoPreference(
                        context,
                        context.getString(R.string.thermal_details_power_modem_title),
                        powerModemBody));
            }
        }

        FooterPreference footer = new FooterPreference(context);
        footer.setTitle(R.string.thermal_details_intro);
        footer.setSelectable(false);
        screen.addPreference(footer);

        setPreferenceScreen(screen);
    }

    private static Preference createInfoPreference(Context context, String title, String summary) {
        Preference pref = new Preference(context);
        pref.setTitle(title);
        pref.setSummary(summary);
        pref.setPersistent(false);
        pref.setSelectable(false);
        pref.setSingleLineTitle(false);
        return pref;
    }

    private static String getClusterRoleLabel(Context context, int index, int total) {
        if (total <= 1) {
            return context.getString(R.string.thermal_details_cluster_generic);
        }
        if (index == 0) {
            return context.getString(R.string.thermal_details_cluster_little);
        }
        if (index == total - 1) {
            return context.getString(R.string.thermal_details_cluster_prime);
        }
        return context.getString(R.string.thermal_details_cluster_gold);
    }

    private static String buildGpuBody(Context context, ThermalProfileDetails details) {
        if (details.gpuSteps.isEmpty()) {
            return context.getString(R.string.thermal_details_gpu_unlimited);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < details.gpuSteps.size(); i++) {
            ThermalProfileDetails.GpuStep step = details.gpuSteps.get(i);
            if (i > 0) {
                sb.append('\n');
            }
            if (step.freqMhz > 0 && details.gpuMaxLevel > 0) {
                sb.append(context.getString(R.string.thermal_details_gpu_step_full,
                        step.tempLabel, step.freqMhz, step.level, details.gpuMaxLevel));
            } else if (step.freqMhz > 0) {
                sb.append(context.getString(R.string.thermal_details_gpu_step_mhz,
                        step.tempLabel, step.freqMhz, step.level));
            } else {
                sb.append(context.getString(R.string.thermal_details_gpu_step_level,
                        step.tempLabel, step.level));
            }
        }
        return context.getString(R.string.thermal_details_gpu_body, sb.toString());
    }

    private static String buildHotplugBody(Context context, ThermalProfileDetails details) {
        if (details.hotplug == null || details.hotplug.cores.isEmpty()) {
            return context.getString(R.string.thermal_details_hotplug_none);
        }
        String coresList = String.join(", ", details.hotplug.cores);
        return context.getString(R.string.thermal_details_hotplug_body,
                details.hotplug.tempLabel, coresList);
    }

    private static String buildBrightnessBody(Context context, ThermalProfileDetails details) {
        StringBuilder sb = new StringBuilder();
        if (!details.brightnessSteps.isEmpty()) {
            ThermalProfileDetails.Step first = details.brightnessSteps.get(0);
            ThermalProfileDetails.Step last =
                    details.brightnessSteps.get(details.brightnessSteps.size() - 1);
            if (details.brightnessSteps.size() == 1) {
                sb.append(context.getString(R.string.thermal_details_brightness_single,
                        first.tempLabel, first.value));
            } else {
                sb.append(context.getString(R.string.thermal_details_brightness_range,
                        first.tempLabel, first.value, last.tempLabel, last.value));
            }
        }
        if (details.hbmDisableTemp != null && !details.hbmDisableTemp.isEmpty()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(context.getString(R.string.thermal_details_hbm_body,
                    details.hbmDisableTemp));
        }
        return sb.toString();
    }

    private static String buildChargingAndModemBody(Context context, ThermalProfileDetails details) {
        StringBuilder sb = new StringBuilder();
        if (details.wiredChargeStartTemp != null && details.wiredChargeEndTemp != null) {
            sb.append(context.getString(R.string.thermal_details_wired_charge,
                    details.wiredChargeStartTemp, details.wiredChargeEndTemp));
        }
        if (details.wirelessChargeStartTemp != null && details.wirelessChargeEndTemp != null) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(context.getString(R.string.thermal_details_wireless_charge,
                    details.wirelessChargeStartTemp, details.wirelessChargeEndTemp));
        }
        if (details.modem5gFallbackTemp != null && !details.modem5gFallbackTemp.isEmpty()) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(context.getString(R.string.thermal_details_modem_5g,
                    details.modem5gFallbackTemp));
        }
        return sb.toString();
    }
}
