package com.recipemate.ai;

import android.app.AlertDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

public class FavoritesActivity extends AppCompatActivity {

    private LinearLayout favoritesContainer;
    private TextView emptyFavorites, favoriteCount;

    private JSONArray favorites;
    private String filter = "";

    private final String PREFS = "RecipeMateFavorites";
    private final String KEY = "favorites";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_favorites);
        EdgeFix.apply(this);

        favoritesContainer = findViewById(R.id.favoritesContainer);
        emptyFavorites = findViewById(R.id.emptyFavorites);
        favoriteCount = findViewById(R.id.favoriteCount);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        String q = getIntent().getStringExtra("query");
        if (q != null) filter = q.toLowerCase().trim();

        loadFavorites();
        displayFavorites();

        CloudSync.syncDown(this, PREFS, KEY, "favorites");
    }

    private void loadFavorites() {
        String saved = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY, "[]");

        try {
            favorites = new JSONArray(saved);
        } catch (Exception e) {
            favorites = new JSONArray();
        }
    }

    private void saveFavorites() {
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putString(KEY, favorites.toString())
                .apply();
        CloudSync.push("favorites", favorites.toString());
    }

    public static void saveFavorite(
            android.content.Context context, String recipe) {

        try {
            String saved = context.getSharedPreferences(
                            "RecipeMateFavorites", MODE_PRIVATE)
                    .getString("favorites", "[]");

            JSONArray array = new JSONArray(saved);

            for (int i = 0; i < array.length(); i++) {
                if (array.getJSONObject(i).getString("recipe")
                        .equals(recipe)) {
                    return;
                }
            }

            JSONObject item = new JSONObject();
            item.put("recipe", recipe);
            array.put(item);

            context.getSharedPreferences("RecipeMateFavorites", MODE_PRIVATE)
                    .edit()
                    .putString("favorites", array.toString())
                    .apply();
            CloudSync.push("favorites", array.toString());

        } catch (Exception ignored) {
        }
    }

    private void deleteFavorite(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Remove Favorite")
                .setMessage("Remove this recipe from favorites?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    favorites.remove(position);
                    saveFavorites();
                    displayFavorites();
                    Toast.makeText(this, "Favorite removed",
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void displayFavorites() {

        favoritesContainer.removeAllViews();

        int total = favorites.length();
        int shown = 0;

        for (int i = 0; i < total; i++) {

            final int position = i;

            try {
                JSONObject item = favorites.getJSONObject(i);
                String recipeText = item.getString("recipe");

                if (!filter.isEmpty()
                        && !recipeText.toLowerCase().contains(filter)) {
                    continue;
                }
                shown++;

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(18, 15, 18, 15);
                card.setBackgroundColor(
                        ContextCompat.getColor(this, R.color.white));

                TextView recipe = new TextView(this);
                recipe.setText(recipeText);
                recipe.setTextSize(15);
                recipe.setTextColor(
                        ContextCompat.getColor(this, R.color.dark_green));

                Button remove = new Button(this);
                remove.setText("Remove ♥");
                remove.setOnClickListener(v -> deleteFavorite(position));

                card.addView(recipe);
                card.addView(remove);

                LinearLayout.LayoutParams params =
                        new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT);

                params.setMargins(0, 0, 0, 14);
                favoritesContainer.addView(card, params);

            } catch (Exception ignored) {
            }
        }

        if (filter.isEmpty()) {
            favoriteCount.setText(total + " saved recipes");
        } else {
            favoriteCount.setText(shown + " of " + total
                    + " recipes match \"" + filter + "\"");
        }

        if (shown == 0) {
            emptyFavorites.setText(filter.isEmpty()
                    ? "No saved recipes yet."
                    : "No saved recipes match \"" + filter + "\". Go back to see all.");
            emptyFavorites.setVisibility(TextView.VISIBLE);
        } else {
            emptyFavorites.setVisibility(TextView.GONE);
        }
    }
}