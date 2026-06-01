package com.imperium.maps;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.Gravity;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.location.Geocoder;
import android.location.Address;
import android.content.Context;
import android.content.pm.PackageManager;
import android.speech.tts.TextToSpeech;
import android.Manifest;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity implements LocationListener, TextToSpeech.OnInitListener {
    private TextView speedView, unitLabel, maxSpeedView, bearingView, laneGuidanceView, regionView;
    private LocationManager locationManager;
    private TextToSpeech ttsEngine;
    private float maxSpeedMps = 0.0f;
    private float lastBearing = -1.0f;
    private boolean isMetric = false;
    private boolean isTtsReady = false;
    private long lastAudioTime = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        ttsEngine = new TextToSpeech(this, this);
        FrameLayout rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(Color.BLACK);

        FrameLayout mapContainer = new FrameLayout(this);
        mapContainer.setBackgroundColor(Color.parseColor("#0A0F14"));
        rootLayout.addView(mapContainer, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView mockVectorGrid = new TextView(this);
        mockVectorGrid.setText("│  VECTOR MAP ACTIVE  │  SYSTEM LOCK ON");
        mockVectorGrid.setTextColor(Color.parseColor("#112233"));
        mockVectorGrid.setTextSize(12);
        mockVectorGrid.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL));
        mockVectorGrid.setPadding(30, 30, 0, 0);
        mapContainer.addView(mockVectorGrid);

        LinearLayout hudDock = new LinearLayout(this);
        hudDock.setOrientation(LinearLayout.HORIZONTAL);
        hudDock.setBackgroundColor(Color.parseColor("#CC000000"));
        hudDock.setPadding(40, 20, 40, 20);
        hudDock.setWeightSum(3f);

        FrameLayout.LayoutParams dockParams = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dockParams.gravity = Gravity.BOTTOM;
        rootLayout.addView(hudDock, dockParams);

        LinearLayout velocityBlock = new LinearLayout(this);
        velocityBlock.setOrientation(LinearLayout.VERTICAL);
        speedView = createTextView("00", 75, Color.WHITE, Typeface.BOLD);
        unitLabel = createTextView("MPH", 12, Color.parseColor("#00E5FF"), Typeface.BOLD);
        velocityBlock.addView(speedView);
        velocityBlock.addView(unitLabel);
        hudDock.addView(velocityBlock, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout trajectoryBlock = new LinearLayout(this);
        trajectoryBlock.setOrientation(LinearLayout.VERTICAL);
        trajectoryBlock.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView trajectoryHeader = createTextView("LANE TRAJECTORY", 11, Color.GRAY, Typeface.NORMAL);
        laneGuidanceView = createTextView("[  │  ▲  │  ]", 28, Color.parseColor("#00FF66"), Typeface.BOLD);
        laneGuidanceView.setPadding(0, 10, 0, 0);
        trajectoryBlock.addView(trajectoryHeader);
        trajectoryBlock.addView(laneGuidanceView);
        hudDock.addView(trajectoryBlock, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout diagnosticBlock = new LinearLayout(this);
        diagnosticBlock.setOrientation(LinearLayout.VERTICAL);
        diagnosticBlock.setGravity(Gravity.RIGHT);
        maxSpeedView = createTextView("MAX: 00", 14, Color.LIGHT_GRAY, Typeface.MONOSPACE);
        bearingView = createTextView("HDG: ---", 14, Color.LIGHT_GRAY, Typeface.MONOSPACE);
        regionView = createTextView("LOC: SYNCING", 12, Color.parseColor("#FFCC00"), Typeface.BOLD);
        diagnosticBlock.addView(maxSpeedView);
        diagnosticBlock.addView(bearingView);
        diagnosticBlock.addView(regionView);
        hudDock.addView(diagnosticBlock, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        setContentView(rootLayout);

        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 101);
        } else {
            startTracking();
        }
    }

    private TextView createTextView(String text, int size, int color, int style) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(size);
        tv.setTextColor(color);
        tv.setTypeface(Typeface.create(Typeface.MONOSPACE, style));
        return tv;
    }

    private void startTracking() {
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 250, 0, this);
        } catch (SecurityException ignored) {}
    }

    @Override
    public void onOnInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            ttsEngine.setLanguage(Locale.UK);
            isTtsReady = true;
            executeVoiceEngine("Premium instrumentation loaded.");
        }
    }

    private void executeVoiceEngine(String instruction) {
        long currentTimestamp = System.currentTimeMillis();
        if (isTtsReady && ttsEngine != null && (currentTimestamp - lastAudioTime > 4500)) {
            ttsEngine.speak(instruction, TextToSpeech.QUEUE_FLUSH, null, null);
            lastAudioTime = currentTimestamp;
        }
    }

    @Override
    public void onLocationChanged(Location location) {
        if (location != null) {
            syncGeofenceUnits(location.getLatitude(), location.getLongitude());
            float mps = location.getSpeed();
            double mathSpeed = isMetric ? (mps * 3.6) : (mps * 2.23694);
            int roundedSpeed = (int) Math.round(mathSpeed);
            speedView.setText(roundedSpeed < 10 ? "0" + roundedSpeed : String.valueOf(roundedSpeed));
            unitLabel.setText(isMetric ? "KM/H" : "MPH");

            if (roundedSpeed > 70 && !isMetric) {
                speedView.setTextColor(Color.parseColor("#FF3333"));
                executeVoiceEngine("Check current velocity.");
            } else {
                speedView.setTextColor(Color.WHITE);
            }

            if (mps > maxSpeedMps) {
                maxSpeedMps = mps;
                int displayMax = (int) Math.round(isMetric ? maxSpeedMps * 3.6 : maxSpeedMps * 2.23694);
                maxSpeedView.setText("MAX: " + displayMax);
            }

            if (location.hasBearing()) {
                float bearing = location.getBearing();
                String txtHeading = "N";
                if (bearing >= 22.5 && bearing < 67.5) txtHeading = "NE";
                else if (bearing >= 67.5 && bearing < 112.5) txtHeading = "E";
                else if (bearing >= 112.5 && bearing < 157.5) txtHeading = "SE";
                else if (bearing >= 157.5 && bearing < 202.5) txtHeading = "S";
                else if (bearing >= 202.5 && bearing < 247.5) txtHeading = "SW";
                else if (bearing >= 247.5 && bearing < 292.5) txtHeading = "W";
                else if (bearing >= 292.5 && bearing < 337.5) txtHeading = "NW";
                bearingView.setText("HDG: " + Math.round(bearing) + "° " + txtHeading);

                if (lastBearing >= 0.0f) {
                    float delta = bearing - lastBearing;
                    if (delta > 180) delta -= 360;
                    if (delta < -180) delta += 360;

                    if (delta > 1.8f) {
                        laneGuidanceView.setText("[  │  │ ◄▲]"); 
                        laneGuidanceView.setTextColor(Color.parseColor("#FF3333"));
                        executeVoiceEngine("Adjusting path left.");
                    } else if (delta < -1.8f) {
                        laneGuidanceView.setText("[▲► │  │  ]"); 
                        laneGuidanceView.setTextColor(Color.parseColor("#FF3333"));
                        executeVoiceEngine("Adjusting path right.");
                    } else {
                        laneGuidanceView.setText("[  │  ▲  │  ]"); 
                        laneGuidanceView.setTextColor(Color.parseColor("#00FF66"));
                    }
                }
                lastBearing = bearing;
            }
        }
    }

    private void syncGeofenceUnits(double lat, double lon) {
        try {
            Geocoder geocoder = new Geocoder(this, Locale.getDefault());
            List<Address> listings = geocoder.getFromLocation(lat, lon, 1);
            if (listings != null && !listings.isEmpty()) {
                String parsedCode = listings.get(0).getCountryCode();
                if (parsedCode != null) {
                    regionView.setText("LOC: " + parsedCode.toUpperCase());
                    boolean initialMetric = isMetric;
                    if (parsedCode.equalsIgnoreCase("GB") || parsedCode.equalsIgnoreCase("UK") || parsedCode.equalsIgnoreCase("US")) {
                        isMetric = false;
                    } else {
                        isMetric = true;
                    }
                    if (initialMetric != isMetric) {
                        executeVoiceEngine(isMetric ? "Calibrating metric system." : "Calibrating imperial system.");
                    }
                }
            }
        } catch (Exception fallback) {
            regionView.setText("LOC: UK (FIXED)");
            isMetric = false;
        }
    }

    @Override protected void onDestroy() { if (ttsEngine != null) { ttsEngine.stop(); ttsEngine.shutdown(); } super.onDestroy(); }
    @Override public void onRequestPermissionsResult(int rc, String[] p, int[] r) { if (rc == 101 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) startTracking(); }
    @Override public void onStatusChanged(String p, int s, Bundle e) {}
    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}
}
