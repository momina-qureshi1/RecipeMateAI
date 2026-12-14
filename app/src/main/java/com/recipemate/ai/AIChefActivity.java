package com.recipemate.ai;

import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AIChefActivity extends AppCompatActivity {

    private static final String LOCAL_MODEL_NAME = "gemma3-1b-it-int4.task";
    private static final String BUTTON_TEXT = "Generate My Recipe ✨";

    private EditText ingredientsInput;
    private Button generateButton, saveFavoriteButton, usePantryButton, shareButton;
    private TextView recipeResult, loadingText;

    private GenerativeModelFutures model;
    private String latestRecipe = "";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Object llmLock = new Object();
    private LlmInference llm;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_chef);
        EdgeFix.apply(this);

        ingredientsInput = findViewById(R.id.ingredientsInput);
        generateButton = findViewById(R.id.generateButton);
        recipeResult = findViewById(R.id.recipeResult);
        loadingText = findViewById(R.id.loadingText);
        saveFavoriteButton = findViewById(R.id.saveFavoriteButton);
        usePantryButton = findViewById(R.id.usePantryButton);
        shareButton = findViewById(R.id.shareButton);

        saveFavoriteButton.setVisibility(View.GONE);
        shareButton.setVisibility(View.GONE);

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

        usePantryButton.setOnClickListener(v -> fillFromPantry());

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        FirebaseApp.initializeApp(this);
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance());

        GenerativeModel ai = FirebaseAI
                .getInstance(GenerativeBackend.googleAI())
                .generativeModel("gemini-3.5-flash-lite");
        model = GenerativeModelFutures.from(ai);

        generateButton.setOnClickListener(v -> generateRecipe());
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
                        + ingredients + ". " +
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
                        + ingredients + ". Use exactly this format:\n"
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
            saveFavoriteButton.setVisibility(View.VISIBLE);
            shareButton.setVisibility(View.VISIBLE);
        } else {
            Toast.makeText(this, "No recipe was generated. Try again.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
        try {
            if (llm != null) llm.close();
        } catch (Throwable ignored) {
        }
    }
}