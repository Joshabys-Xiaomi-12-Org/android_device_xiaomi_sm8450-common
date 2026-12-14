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
import android.content.Intent;
import android.os.Bundle;

import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity;
import com.android.settingslib.widget.ExpressiveDesignEnabledProvider;

/**
 * Full-screen Material 3 Expressive details page for a Xiaomi thermal profile.
 */
public class ThermalProfileDetailsActivity extends CollapsingToolbarBaseActivity
        implements ExpressiveDesignEnabledProvider {

    public static final String EXTRA_PROFILE_STATE = "profile_state";

    public static void launch(Context context, int state) {
        Intent intent = new Intent(context, ThermalProfileDetailsActivity.class);
        intent.putExtra(EXTRA_PROFILE_STATE, state);
        context.startActivity(intent);
    }

    @Override
    public boolean isExpressiveDesignEnabled() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        int state = getIntent().getIntExtra(EXTRA_PROFILE_STATE, ThermalUtils.STATE_DEFAULT);
        setTitle(ThermalUtils.getProfileTitleWithCode(this, state));

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(com.android.settingslib.collapsingtoolbar.R.id.content_frame,
                            ThermalProfileDetailsFragment.newInstance(state),
                            "thermal_profile_details")
                    .commit();
        }
    }
}
