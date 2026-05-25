package com.example.newsenda.ui;

import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.newsenda.R;
import com.example.newsenda.data.SessionLogScanner;
import com.example.newsenda.data.SessionLogSummary;

import java.io.File;
import java.util.List;

public final class SessionLogsActivity extends AppCompatActivity {
    private LinearLayout sessionList;
    private TextView emptyText;
    // Keep the LSL diagnostics code nearby for future debugging, but hide it from normal Logs UI.
    // private TextView lslDiagnosticsText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_session_logs);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.sessionLogsRoot), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        sessionList = findViewById(R.id.sessionLogList);
        emptyText = findViewById(R.id.sessionLogEmpty);
        // lslDiagnosticsText = findViewById(R.id.lslDiagnostics);
        // updateLslDiagnostics();
        populateSessions(new SessionLogScanner().scanSessions(this));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // updateLslDiagnostics();
    }

    /*
    private void updateLslDiagnostics() {
        if (lslDiagnosticsText == null) {
            return;
        }
        lslDiagnosticsText.setText(getString(
                R.string.lsl_diagnostics,
                LSL.getActiveOutletCount(),
                LSL.getLastError(),
                LSL.getStreamCreationResults()
        ));
    }
    */

    private void populateSessions(List<SessionLogSummary> summaries) {
        sessionList.removeAllViews();
        emptyText.setVisibility(summaries.isEmpty() ? View.VISIBLE : View.GONE);
        for (SessionLogSummary summary : summaries) {
            sessionList.addView(createSessionRow(summary));
        }
    }

    private View createSessionRow(SessionLogSummary summary) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(0), dp(10), dp(0), dp(10));
        container.setClickable(true);

        TextView title = new TextView(this);
        title.setText(summary.getSessionId());
        title.setTextSize(18f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        container.addView(title);

        TextView details = new TextView(this);
        details.setText(buildDetails(summary));
        details.setTextSize(14f);
        details.setPadding(dp(12), dp(8), dp(0), dp(0));
        details.setVisibility(View.GONE);
        container.addView(details);

        container.setOnClickListener(v ->
                details.setVisibility(details.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE)
        );
        return container;
    }

    private String buildDetails(SessionLogSummary summary) {
        StringBuilder builder = new StringBuilder();
        builder.append("video: ").append(fileNameOrMissing(summary.getVideoFile())).append('\n');
        builder.append("meta: ").append(fileNameOrMissing(summary.getMetaFile())).append('\n');
        builder.append("frame markers: ").append(fileNameOrMissing(summary.getFrameMarkersFile())).append('\n');
        builder.append("frame marker count: ").append(countOrMissing(summary.getFrameMarkerCount())).append('\n');
        builder.append("duration: ").append(SessionLogScanner.formatDuration(summary.getDurationMs())).append('\n');
        builder.append("sensor csv:\n");
        if (summary.getSensorCsvFiles().isEmpty()) {
            builder.append("missing");
        } else {
            for (SessionLogSummary.SensorCsvInfo sensorCsvInfo : summary.getSensorCsvFiles()) {
                builder.append(fileNameOrMissing(sensorCsvInfo.getFile()))
                        .append(": ")
                        .append(countOrMissing(sensorCsvInfo.getSampleCount()))
                        .append(" samples")
                        .append('\n');
            }
        }
        return builder.toString().trim();
    }

    private String fileNameOrMissing(File file) {
        return file == null ? getString(R.string.missing) : file.getName();
    }

    private String countOrMissing(long count) {
        return count < 0L ? getString(R.string.missing) : String.valueOf(count);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
