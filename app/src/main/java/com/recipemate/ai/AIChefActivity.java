package com.recipemate.ai;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.FutureCallback;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.FirebaseApp;
import com.google.firebase.ai.FirebaseAI;
import com.google.firebase.ai.GenerativeModel;
import com.google.firebase.ai.java.GenerativeModelFutures;
import com.google.firebase.ai.type.Content;
import com.google.firebase.ai.type.GenerateContentResponse;
import com.google.firebase.ai.type.GenerativeBackend;
import com.google.firebase.appcheck.FirebaseAppCheck;
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory;
import com.google.mediapipe.tasks.genai.llminference.LlmInference;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AIChefActivity extends AppCompatActivity {

    private static final String LOCAL_MODEL_NAME = "gemma3-1b-it-int4.task";
    private static final String BUTTON_TEXT = "Generate My Recipe ✨";

    private EditText ingredientsInput;
    private Button generateButton, saveFavoriteButton, usePantryButton,
            shareButton, speakButton;
    private CheckBox prefVegetarian, prefSpicy, prefQuick, prefHealthy;
    private TextView recipeResult, loadingText, modeBadge;

    private GenerativeModelFutures model;
    private String latestRecipe = "";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Object llmLock = new Object();
    private LlmInference llm;
    private final java.util.List<String> expiringNames = new java.util.ArrayList<>();
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private boolean speaking = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_chef);
        EdgeFix.apply(this);

        ingredientsInput = findViewById(R.id.ingredientsInput);
        generateButton = findViewById(R.id.generateButton);
        recipeResult = findViewById(R.id.recipeResult);
        loadingText = findViewById(R.id.loadingText);
        modeBadge = findViewById(R.id.modeBadge);
        saveFavoriteButton = findViewById(R.id.saveFavoriteButton);
        usePantryButton = findViewById(R.id.usePantryButton);
        shareButton = findViewById(R.id.shareButton);
        speakButton = findViewById(R.id.speakButton);
        prefVegetarian = findViewById(R.id.prefVegetarian);
        prefSpicy = findViewById(R.id.prefSpicy);
        prefQuick = findViewById(R.id.prefQuick);
        prefHealthy = findViewById(R.id.prefHealthy);

        saveFavoriteButton.setVisibility(View.GONE);
        shareButton.setVisibility(View.GONE);
        speakButton.setVisibility(View.GONE);

        saveFavoriteButton.setOnClickListener(view -> {
            if (!latestRecipe.isEmpty()) {
                FavoritesActivity.saveFavorite(AIChefActivity.this, latestRecipe);
                Toast.makeText(AIChefActivity.this,
                        "Recipe saved to Favorites!", Toast.LENGTH_SHORT).show();
            }
        });

        shareButton.setOnClickListener(v -> {
            if (!latestRecipe.isEmpty()) {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, latestRecipe);
                startActivity(Intent.createChooser(share, "Share recipe"));
            }
        });

        speakButton.setOnClickListener(v -> toggleSpeech());
        usePantryButton.setOnClickListener(v -> fillFromPantrySmart());

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        setupSpeech();

        FirebaseApp.initializeApp(this);
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance());

        GenerativeModel ai = FirebaseAI
                .getInstance(GenerativeBackend.googleAI())
                .generativeModel("gemini-3.5-flash-lite");
        model = GenerativeModelFutures.from(ai);

        generateButton.setOnClickListener(v -> generateRecipe());
    }

    // ---------- Text to speech ----------

    private void setupSpeech() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int result = tts.setLanguage(Locale.US);
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA
                        && result != TextToSpeech.LANG_NOT_SUPPORTED;
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) { }

                    @Override
                    public void onDone(String utteranceId) {
                        runOnUiThread(() -> setSpeaking(false));
                    }

                    @Override
                    public void onError(String utteranceId) {
                        runOnUiThread(() -> setSpeaking(false));
                    }
                });
            }
        });
    }

    private void toggleSpeech() {
        if (!ttsReady) {
            Toast.makeText(this, "Voice is not available on this phone.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (speaking) {
            stopSpeech();
            return;
        }
        if (latestRecipe.isEmpty()) return;

        String text = latestRecipe.replaceAll("[*#_`]", "");
        int max = TextToSpeech.getMaxSpeechInputLength();
        if (text.length() > max) text = text.substring(0, max);

        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "recipe");
        setSpeaking(true);
    }

    private void stopSpeech() {
        if (tts != null) tts.stop();
        setSpeaking(false);
    }

    private void setSpeaking(boolean value) {
        speaking = value;
        speakButton.setText(value ? "⏹ Stop reading" : "🔊 Read aloud");
    }

    // ---------- Preferences ----------

    private String buildPreferences() {
        return buildPreferencesBase() + expiringNote();
    }

    private String expiringNote() {
        String typed = ingredientsInput.getText().toString().toLowerCase();
        StringBuilder sb = new StringBuilder();
        for (String n : expiringNames) {
            if (typed.contains(n.toLowerCase())) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(n);
            }
        }
        if (sb.length() == 0) return "";
        return " Use up these ingredients first because they expire soon: " + sb + ".";
    }

    private long daysLeft(String date) {
        try {
            java.util.Date exp = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date);
            java.util.Calendar t = java.util.Calendar.getInstance();
            t.set(java.util.Calendar.HOUR_OF_DAY, 0);
            t.set(java.util.Calendar.MINUTE, 0);
            t.set(java.util.Calendar.SECOND, 0);
            t.set(java.util.Calendar.MILLISECOND, 0);
            return Math.round((exp.getTime() - t.getTimeInMillis()) / 86400000.0);
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    private void fillFromPantrySmart() {
        expiringNames.clear();
        try {
            String saved = getSharedPreferences("RecipeMatePantry", MODE_PRIVATE)
                    .getString("ingredients", "[]");
            JSONArray arr = new JSONArray(saved);

            java.util.List<String> soon = new java.util.ArrayList<>();
            java.util.List<String> normal = new java.util.ArrayList<>();
            int expired = 0;

            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.getJSONObject(i);
                String name = item.getString("name");
                String exp = item.optString("expiry", "");

                if (!exp.isEmpty()) {
                    long d = daysLeft(exp);
                    if (d < 0) {
                        expired++;
                        continue;
                    }
                    if (d <= 3) {
                        soon.add(name);
                        expiringNames.add(name);
                        continue;
                    }
                }
                normal.add(name);
            }

            StringBuilder sb = new StringBuilder();
            for (String n : soon) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(n);
            }
            for (String n : normal) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(n);
            }

            if (sb.length() == 0) {
                Toast.makeText(this, expired > 0
                                ? "Only expired items found. Please update your pantry."
                                : "Your pantry is empty. Add ingredients first.",
                        Toast.LENGTH_LONG).show();
                return;
            }

            ingredientsInput.setText(sb.toString());
            ingredientsInput.setError(null);

            String msg = soon.isEmpty()
                    ? "Pantry ingredients added."
                    : "Expiring soon placed first: " + soon.size() + " item(s).";
            if (expired > 0) msg += " Skipped " + expired + " expired item(s).";
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show();

        } catch (Exception e) {
            Toast.makeText(this, "Could not read your pantry.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private String buildPreferencesBase() {
        StringBuilder sb = new StringBuilder();
        if (prefVegetarian.isChecked()) sb.append("vegetarian (no meat, no fish), ");
        if (prefSpicy.isChecked()) sb.append("spicy, ");
        if (prefQuick.isChecked()) sb.append("ready in under 20 minutes, ");
        if (prefHealthy.isChecked()) sb.append("healthy and low in oil and sugar, ");
        if (sb.length() == 0) return "";
        sb.setLength(sb.length() - 2);
        return " The recipe must be: " + sb + ".";
    }

    // ---------- Pantry ----------

    private void fillFromPantry() {
        try {
            String saved = getSharedPreferences("RecipeMatePantry", MODE_PRIVATE)
                    .getString("ingredients", "[]");
            JSONArray arr = new JSONArray(saved);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.getJSONObject(i);
                if (sb.length() > 0) sb.append(", ");
                sb.append(item.getString("name"));
            }
            if (sb.length() == 0) {
                Toast.makeText(this, "Your pantry is empty. Add ingredients first.",
                        Toast.LENGTH_LONG).show();
            } else {
                ingredientsInput.setText(sb.toString());
                ingredientsInput.setError(null);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Could not read your pantry.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Main entry ----------

    private void generateRecipe() {
        String ingredients = ingredientsInput.getText().toString().trim();
        if (ingredients.isEmpty()) {
            ingredientsInput.setError("Enter your available ingredients");
            return;
        }

        stopSpeech();
        generateButton.setEnabled(false);
        generateButton.setText("Generating...");
        recipeResult.setVisibility(View.GONE);
        loadingText.setVisibility(View.VISIBLE);

        if (isOnline()) {
            loadingText.setText("Online AI is cooking up your recipe...");
            generateOnline(ingredients);
        } else {
            generateOffline(ingredients);
        }
    }

    private boolean isOnline() {
        ConnectivityManager cm =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        Network network = cm.getActiveNetwork();
        if (network == null) return false;
        NetworkCapabilities caps = cm.getNetworkCapabilities(network);
        return caps != null
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    }

    // ---------- Online: Firebase Gemini ----------

    private void generateOnline(String ingredients) {
        String prompt =
                "You are RecipeMate AI, a helpful cooking assistant. " +
                        "Create one practical recipe using these ingredients: "
                        + ingredients + "." + buildPreferences() + " " +
                        "You may suggest a few common additional ingredients. " +
                        "Give the response in this format:\n\n" +
                        "RECIPE NAME\n\n" +
                        "Preparation Time:\n" +
                        "Cooking Time:\n\n" +
                        "INGREDIENTS:\n" +
                        "List ingredients and quantities.\n\n" +
                        "INSTRUCTIONS:\n" +
                        "Give clear numbered cooking steps.\n\n" +
                        "CHEF'S TIP:\n" +
                        "Give one useful cooking tip.";

        Content content = new Content.Builder().addText(prompt).build();
        ListenableFuture<GenerateContentResponse> response = model.generateContent(content);

        Futures.addCallback(response, new FutureCallback<GenerateContentResponse>() {
            @Override
            public void onSuccess(GenerateContentResponse result) {
                showRecipe(result.getText());
            }

            @Override
            public void onFailure(Throwable error) {
                if (localModelFile().exists()) {
                    loadingText.setText("Online AI unavailable. Switching to offline AI...");
                    generateOffline(ingredients);
                } else {
                    finishLoading();
                    Toast.makeText(AIChefActivity.this,
                            "AI Error: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                }
            }
        }, ContextCompat.getMainExecutor(this));
    }

    // ---------- Offline: on-device Gemma ----------

    private File localModelFile() {
        return new File(getExternalFilesDir(null), LOCAL_MODEL_NAME);
    }

    private void generateOffline(String ingredients) {
        File modelFile = localModelFile();
        if (!modelFile.exists()) {
            finishLoading();
            Toast.makeText(this,
                    "Offline AI model not found on this phone.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        loadingText.setVisibility(View.VISIBLE);
        loadingText.setText("Offline AI is thinking on your phone... this can take a minute.");

        String prompt =
                "You are a cooking assistant. Create one simple recipe using: "
                        + ingredients + "." + buildPreferences()
                        + " Use exactly this format:\n"
                        + "RECIPE NAME\n"
                        + "Preparation Time:\n"
                        + "Cooking Time:\n"
                        + "INGREDIENTS:\n"
                        + "INSTRUCTIONS: (numbered steps)\n"
                        + "CHEF'S TIP:\n"
                        + "Keep it short.";

        executor.execute(() -> {
            try {
                synchronized (llmLock) {
                    if (llm == null) {
                        LlmInference.LlmInferenceOptions options =
                                LlmInference.LlmInferenceOptions.builder()
                                        .setModelPath(modelFile.getAbsolutePath())
                                        .setMaxTokens(768)
                                        .setPreferredBackend(LlmInference.Backend.CPU)
                                        .build();
                        llm = LlmInference.createFromOptions(this, options);
                    }
                }
                String answer = llm.generateResponse(prompt);
                runOnUiThread(() -> {
                    showRecipe(answer);
                    Toast.makeText(this, "Generated offline on your phone",
                            Toast.LENGTH_SHORT).show();
                });
            } catch (Throwable t) {
                runOnUiThread(() -> {
                    finishLoading();
                    Toast.makeText(this,
                            "Offline AI error: " + t.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    // ---------- UI helpers ----------

    private void finishLoading() {
        loadingText.setVisibility(View.GONE);
        generateButton.setEnabled(true);
        generateButton.setText(BUTTON_TEXT);
    }

    private void showRecipe(String answer) {
        finishLoading();
        if (answer != null && !answer.trim().isEmpty()) {
            latestRecipe = answer;
            recipeResult.setText(answer);
            recipeResult.setVisibility(View.VISIBLE);
            speakButton.setVisibility(View.VISIBLE);
            saveFavoriteButton.setVisibility(View.VISIBLE);
            shareButton.setVisibility(View.VISIBLE);
        } else {
            Toast.makeText(this, "No recipe was generated. Try again.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateModeBadge();
    }

    private void updateModeBadge() {
        boolean online = isOnline();
        boolean hasLocal = localModelFile().exists();
        if (online) {
            modeBadge.setText(hasLocal
                    ? "🟢 Online: Gemini AI (offline AI ready as backup)"
                    : "🟢 Online: Gemini AI");
        } else if (hasLocal) {
            modeBadge.setText("📴 Offline: on-device AI (Gemma)");
        } else {
            modeBadge.setText("📴 Offline: AI model not installed");
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        stopSpeech();
    }
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        executor.shutdown();
        try {
            if (llm != null) llm.close();
        } catch (Throwable ignored) {
        }
    }
}