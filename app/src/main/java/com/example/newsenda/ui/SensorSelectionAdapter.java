package com.example.newsenda.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.TextView;

import com.example.newsenda.R;
import com.example.newsenda.data.SettingsRepository;
import com.example.newsenda.sensor.SensorTypeConfig;

import java.util.List;

public final class SensorSelectionAdapter extends BaseAdapter {
    private final SettingsRepository settingsRepository;
    private final List<SensorTypeConfig> streams;

    public SensorSelectionAdapter(SettingsRepository settingsRepository, List<SensorTypeConfig> streams) {
        this.settingsRepository = settingsRepository;
        this.streams = streams;
    }

    @Override
    public int getCount() {
        return streams.size();
    }

    @Override
    public SensorTypeConfig getItem(int position) {
        return streams.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        if (view == null) {
            view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_sensor_stream, parent, false);
        }
        SensorTypeConfig stream = getItem(position);
        CheckBox enabledCheckBox = view.findViewById(R.id.streamEnabled);
        TextView nameTextView = view.findViewById(R.id.streamName);
        TextView detailTextView = view.findViewById(R.id.streamDetail);
        enabledCheckBox.setOnCheckedChangeListener(null);
        nameTextView.setText(stream.getDisplayName());
        int rate = settingsRepository.getSamplingRateHz(stream);
        detailTextView.setText(parent.getContext().getString(R.string.stream_detail, stream.getChannelCount(), rate));
        enabledCheckBox.setChecked(settingsRepository.getStreamSelection().isEnabled(stream.getStreamId()));
        enabledCheckBox.setOnCheckedChangeListener((buttonView, isChecked) ->
                settingsRepository.setStreamEnabled(stream.getStreamId(), isChecked)
        );
        view.setOnClickListener(v -> enabledCheckBox.performClick());
        return view;
    }
}
