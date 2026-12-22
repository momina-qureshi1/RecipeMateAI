package com.recipemate.ai;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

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

    // ---------- Recipe title ----------

    private String titleOf(String recipe) {
        for (String line : recipe.split("\n")) {
            String t = line.replaceAll("[*#_`]", "").trim();
            if (!t.isEmpty()) {
                return t.length() > 60 ? t.substring(0, 60) : t;
            }
        }
        return "Saved recipe";
    }

    // ---------- Plan this meal ----------

    private void planMeal(String recipeText) {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(this, (view, y, m, d) -> {
            final String date = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
            final String[] types = {"Breakfast", "Lunch", "Dinner", "Snack"};
            new AlertDialog.Builder(this)
                    .setTitle("Meal type")
                    .setItems(types, (dialog, which) ->
                            addToPlanner(titleOf(recipeText), date, types[which]))
                    .show();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH),
                c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void addToPlanner(String name, String date, String type) {
        try {
            SharedPreferences sp = getSharedPreferences("RecipeMatePlanner", MODE_PRIVATE);
            JSONArray arr = new JSONArray(sp.getString("meals", "[]"));

            JSONObject o = new JSONObject();
            o.put("name", name);
            o.put("date", date);
            o.put("type", type);
            arr.put(o);

            sp.edit().putString("meals", arr.toString()).apply();
            CloudSync.push("planner", arr.toString());

            Toast.makeText(this, "Added to Planner: " + type + " on " + date,
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Could not add to Planner",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Delete ----------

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

    // ---------- Display ----------

    private void displayFavorites() {

        favoritesContainer.removeAllViews();

        int total = favorites.length();
        int shown = 0;

        for (int i = 0; i < total; i++) {

            final int position = i;

            try {
                JSONObject item = favorites.getJSONObject(i);
                final String recipeText = item.getString("recipe");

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

                final String title = titleOf(recipeText);

                TextView titleView = new TextView(this);
                titleView.setText(title + "  ▾");
                titleView.setTextSize(17);
                titleView.setTypeface(null, android.graphics.Typeface.BOLD);
                titleView.setTextColor(
                        ContextCompat.getColor(this, R.color.dark_green));

                final TextView body = new TextView(this);
                body.setText(recipeText);
                body.setTextSize(14);
                body.setLineSpacing(6, 1);
                body.setPadding(0, 12, 0, 8);
                body.setTextColor(
                        ContextCompat.getColor(this, R.color.text_dark));
                body.setVisibility(View.GONE);

                titleView.setOnClickListener(v -> {
                    boolean open = body.getVisibility() == View.VISIBLE;
                    body.setVisibility(open ? View.GONE : View.VISIBLE);
                    titleView.setText(title + (open ? "  ▾" : "  ▴"));
                });

                LinearLayout buttons = new LinearLayout(this);
                buttons.setOrientation(LinearLayout.HORIZONTAL);

                Button plan = new Button(this);
                plan.setText("📅 Plan this meal");
                plan.setAllCaps(false);
                plan.setOnClickListener(v -> planMeal(recipeText));

                Button remove = new Button(this);
                remove.setText("Remove ♥");
                remove.setAllCaps(false);
                remove.setOnClickListener(v -> deleteFavorite(position));

                buttons.addView(plan);
                buttons.addView(remove);

                card.addView(titleView);
                card.addView(body);
                card.addView(buttons);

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