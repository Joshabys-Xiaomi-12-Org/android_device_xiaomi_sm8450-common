/*
 * Copyright (C) 2023 Paranoid Android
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

package org.lineageos.settings.speaker;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.preference.Preference;

import com.android.settingslib.widget.MainSwitchPreference;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import org.lineageos.settings.R;

import java.io.IOException;

public class ClearSpeakerFragment extends SettingsBasePreferenceFragment implements
        Preference.OnPreferenceChangeListener {

    private static final String TAG = "ClearSpeakerFragment";
    private static final String PREF_CLEAR_SPEAKER = "clear_speaker_pref";
    private static final int PLAY_DURATION_SEC = 30;

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private MediaPlayer mMediaPlayer;
    private MainSwitchPreference mClearSpeakerPref;
    private AudioManager mAudioManager;
    private int mSavedVolume = -1;
    private int mSecondsLeft = 0;

    private final Runnable mCountdownTick = new Runnable() {
        @Override
        public void run() {
            mSecondsLeft--;
            if (mSecondsLeft <= 0) {
                stopPlaying();
                return;
            }
            if (isAdded() && mClearSpeakerPref != null) {
                mClearSpeakerPref.setSummary(
                        getString(R.string.clear_speaker_countdown, mSecondsLeft));
            }
            mHandler.postDelayed(this, 1000L);
        }
    };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.clear_speaker_settings);

        mAudioManager = requireContext().getSystemService(AudioManager.class);
        mClearSpeakerPref = findPreference(PREF_CLEAR_SPEAKER);
        if (mClearSpeakerPref != null) {
            mClearSpeakerPref.setChecked(false);
            mClearSpeakerPref.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (preference == mClearSpeakerPref) {
            boolean value = (Boolean) newValue;
            if (value) {
                return startPlaying();
            } else {
                stopPlaying();
                return true;
            }
        }
        return false;
    }

    @Override
    public void onStop() {
        super.onStop();
        stopPlaying();
    }

    public boolean startPlaying() {
        stopPlaying();
        if (getActivity() != null) {
            getActivity().setVolumeControlStream(AudioManager.STREAM_MUSIC);
        }
        if (mAudioManager != null) {
            mSavedVolume = mAudioManager.getStreamVolume(AudioManager.STREAM_MUSIC);
            int maxVol = mAudioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxVol, 0);
        }

        mMediaPlayer = new MediaPlayer();
        mMediaPlayer.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build());
        mMediaPlayer.setLooping(true);
        try (AssetFileDescriptor afd = getResources().openRawResourceFd(
                R.raw.clear_speaker_sound)) {
            mMediaPlayer.setDataSource(afd);
            mMediaPlayer.setVolume(1.0f, 1.0f);
            mMediaPlayer.prepare();
            mMediaPlayer.start();
            mSecondsLeft = PLAY_DURATION_SEC;
            if (mClearSpeakerPref != null) {
                mClearSpeakerPref.setSummary(
                        getString(R.string.clear_speaker_countdown, mSecondsLeft));
            }
            mHandler.removeCallbacks(mCountdownTick);
            mHandler.postDelayed(mCountdownTick, 1000L);
            return true;
        } catch (IOException | IllegalArgumentException e) {
            Log.e(TAG, "Failed to play speaker clean sound!", e);
            stopPlaying();
            return false;
        }
    }

    public void stopPlaying() {
        mHandler.removeCallbacks(mCountdownTick);
        if (mMediaPlayer != null) {
            try {
                if (mMediaPlayer.isPlaying()) {
                    mMediaPlayer.stop();
                }
            } catch (IllegalStateException ignored) {
            }
            mMediaPlayer.reset();
            mMediaPlayer.release();
            mMediaPlayer = null;
        }
        if (mAudioManager != null && mSavedVolume >= 0) {
            mAudioManager.setStreamVolume(AudioManager.STREAM_MUSIC, mSavedVolume, 0);
            mSavedVolume = -1;
        }
        mSecondsLeft = 0;
        if (isAdded() && mClearSpeakerPref != null) {
            mClearSpeakerPref.setChecked(false);
            mClearSpeakerPref.setSummary(R.string.clear_speaker_summary);
        }
    }
}
