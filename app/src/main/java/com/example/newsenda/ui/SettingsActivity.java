package com.example.newsenda.ui;

import android.graphics.Color;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.newsenda.R;
import com.example.newsenda.data.SessionCacheCleaner;
import com.example.newsenda.data.SessionStorage;
import com.example.newsenda.data.SettingsRepository;
import com.example.newsenda.sensor.SensorTypeConfig;

public final class SettingsActivity extends AppCompatActivity {
    private SettingsRepository settingsRepository;
    private SensorManager sensorManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_settings);
        settingsRepository = new SettingsRepository(this);
        sensorManager = (SensorManager) getSystemService(SENSOR_SERVICE);

        LinearLayout container = findViewById(R.id.settingsContainer);
        for (SensorTypeConfig stream : SensorTypeConfig.defaultStreams()) {
            if (stream.isAudio()) {
                settingsRepository.setStreamEnabled(stream.getStreamId(), false);
                continue;
            }
            container.addView(createSamplingRateRow(stream));
        }
        addCacheControls(container);
    }

    private LinearLayout createSamplingRateRow(SensorTypeConfig stream) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 16, 0, 16);
        row.setTag(stream);
        boolean available = isStreamAvailable(stream);

        TextView label = new TextView(this);
        label.setText(available
                ? stream.getDisplayName()
                : stream.getDisplayName() + " (" + getString(R.string.sensor_unavailable) + ")");
        label.setEnabled(available);
        if (!available) {
            label.setTextColor(Color.GRAY);
        }
        row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.5f));

        EditText rateInput = new EditText(this);
        rateInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        rateInput.setSingleLine(true);
        rateInput.setEms(4);
        rateInput.setText(String.valueOf(settingsRepository.getSamplingRateHz(stream)));
        rateInput.setEnabled(available);
        rateInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                saveRate(stream, rateInput);
            }
        });
        row.addView(rateInput, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f));

        TextView unit = new TextView(this);
        unit.setText(R.string.hz);
        unit.setPadding(12, 0, 0, 0);
        unit.setEnabled(available);
        row.addView(unit);

        CheckBox enabledCheckBox = new CheckBox(this);
        if (!available) {
            settingsRepository.setStreamEnabled(stream.getStreamId(), false);
        }
        enabledCheckBox.setEnabled(available);
        enabledCheckBox.setChecked(available && settingsRepository.getStreamSelection().isEnabled(stream.getStreamId()));
        enabledCheckBox.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsRepository.setStreamEnabled(stream.getStreamId(), isChecked)
        );
        row.addView(enabledCheckBox);
        return row;
    }

    private boolean isStreamAvailable(SensorTypeConfig stream) {
        return sensorManager != null && sensorManager.getDefaultSensor(stream.getAndroidSensorType()) != null;
    }

    private void addCacheControls(LinearLayout container) {
        TextView spacer = new TextView(this);
        LinearLayout.LayoutParams spacerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        spacerParams.setMargins(0, 32, 0, 8);
        container.addView(spacer, spacerParams);

        Button clearOldButton = new Button(this);
        clearOldButton.setText(R.string.clear_except_recent_five);
        clearOldButton.setOnClickListener(v -> confirmCacheClear(
                R.string.clear_except_recent_five,
                R.string.confirm_clear_except_recent_five,
                () -> SessionCacheCleaner.clearExceptMostRecent(this, 5)
        ));
        container.addView(clearOldButton, fullWidthButtonParams());

        Button clearAllButton = new Button(this);
        clearAllButton.setText(R.string.clear_all_cache);
        clearAllButton.setOnClickListener(v -> confirmCacheClear(
                R.string.clear_all_cache,
                R.string.confirm_clear_all_cache,
                () -> SessionCacheCleaner.clearAll(this)
        ));
        container.addView(clearAllButton, fullWidthButtonParams());

        TextView csvLocation = createStorageLocationText(getString(
                R.string.csv_storage_location,
                SessionStorage.getAppSessionDirectory(this).getAbsolutePath()
        ));
        container.addView(csvLocation, storageTextParams());

        TextView videoLocation = createStorageLocationText(getString(
                R.string.video_storage_location,
                SessionStorage.getGalleryRelativePath()
        ));
        container.addView(videoLocation, storageTextParams());
    }

    private TextView createStorageLocationText(String text) {
        TextView textView = new TextView(this);
        textView.setText(text);
        textView.setTextColor(Color.GRAY);
        textView.setTextSize(13f);
        return textView;
    }

    private LinearLayout.LayoutParams storageTextParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 10, 0, 0);
        return params;
    }

    private LinearLayout.LayoutParams fullWidthButtonParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 8, 0, 0);
        return params;
    }

    private void confirmCacheClear(int titleResId, int messageResId, CacheClearAction action) {
        new AlertDialog.Builder(this)
                .setTitle(titleResId)
                .setMessage(messageResId)
                .setPositiveButton(R.string.yes, (dialog, which) -> {
                    int deletedCount = action.clear();
                    Toast.makeText(
                            this,
                            getString(R.string.cache_clear_result, deletedCount),
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private interface CacheClearAction {
        int clear();
    }

    private void saveRate(SensorTypeConfig stream, EditText rateInput) {
        String value = rateInput.getText().toString();
        if (value.isEmpty()) {
            rateInput.setText(String.valueOf(stream.getDefaultSamplingRateHz()));
            settingsRepository.setSamplingRateHz(stream.getStreamId(), stream.getDefaultSamplingRateHz());
            return;
        }
        try {
            settingsRepository.setSamplingRateHz(stream.getStreamId(), Integer.parseInt(value));
        } catch (NumberFormatException ignored) {
            rateInput.setText(String.valueOf(stream.getDefaultSamplingRateHz()));
            settingsRepository.setSamplingRateHz(stream.getStreamId(), stream.getDefaultSamplingRateHz());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        LinearLayout container = findViewById(R.id.settingsContainer);
        for (int i = 0; i < container.getChildCount(); i++) {
            if (!(container.getChildAt(i) instanceof LinearLayout)) {
                continue;
            }
            LinearLayout row = (LinearLayout) container.getChildAt(i);
            SensorTypeConfig stream = (SensorTypeConfig) row.getTag();
            if (stream == null || stream.isAudio()) {
                continue;
            }
            EditText editText = (EditText) row.getChildAt(1);
            if (stream != null && isStreamAvailable(stream)) {
                saveRate(stream, editText);
            }
        }
    }
}
