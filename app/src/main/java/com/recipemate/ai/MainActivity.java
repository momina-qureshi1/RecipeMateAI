package com.recipemate.ai;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private TextView statPantry, statGrocery, statPlanner, statFavorites, todayMealText;

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        EdgeFix.apply(this);

        statPantry = findViewById(R.id.statPantry);
        statGrocery = findViewById(R.id.statGrocery);
        statPlanner = findViewById(R.id.statPlanner);
        statFavorites = findViewById(R.id.statFavorites);
        todayMealText = findViewById(R.id.todayMealText);

        // Stat boxes
        findViewById(R.id.statPantryBox).setOnClickListener(v -> open(PantryActivity.class));
        findViewById(R.id.statGroceryBox).setOnClickListener(v -> open(GroceryActivity.class));
        findViewById(R.id.statPlannerBox).setOnClickListener(v -> open(PlannerActivity.class));
        findViewById(R.id.statFavoritesBox).setOnClickListener(v -> open(FavoritesActivity.class));

        // Feature cards
        findViewById(R.id.aiChefButton).setOnClickListener(v -> open(AIChefActivity.class));
        findViewById(R.id.pantryCard).setOnClickListener(v -> open(PantryActivity.class));
        findViewById(R.id.plannerCard).setOnClickListener(v -> open(PlannerActivity.class));
        findViewById(R.id.groceryCard).setOnClickListener(v -> open(GroceryActivity.class));
        findViewById(R.id.favoritesCard).setOnClickListener(v -> open(FavoritesActivity.class));
        findViewById(R.id.profileIcon).setOnClickListener(v -> open(ProfileActivity.class));

        // Bottom navigation
        findViewById(R.id.navHome).setOnClickListener(v ->
                Toast.makeText(this, "You are on Home", Toast.LENGTH_SHORT).show());
        findViewById(R.id.navExplore).setOnClickListener(v -> open(AIChefActivity.class));
        findViewById(R.id.navKitchen).setOnClickListener(v -> open(PantryActivity.class));
        findViewById(R.id.navPlanner).setOnClickListener(v -> open(PlannerActivity.class));
        findViewById(R.id.navProfile).setOnClickListener(v -> open(ProfileActivity.class));

        // Search saved recipes
        EditText searchInput = findViewById(R.id.searchInput);
        searchInput.setOnEditorActionListener((textView, actionId, event) -> {
            String query = searchInput.getText().toString().trim();
            if (query.isEmpty()) {
                searchInput.setError("Enter a recipe or ingredient");
            } else {
                Intent i = new Intent(this, FavoritesActivity.class);
                i.putExtra("query", query);
                startActivity(i);
            }
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStats();
    }

    private JSONArray readArray(String prefs, String key) {
        try {
            return new JSONArray(getSharedPreferences(prefs, MODE_PRIVATE)
                    .getString(key, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void updateStats() {
        statPantry.setText(String.valueOf(
                readArray("RecipeMatePantry", "ingredients").length()));
        statFavorites.setText(String.valueOf(
                readArray("RecipeMateFavorites", "favorites").length()));

        // Groceries still to buy
        JSONArray groceries = readArray("RecipeMateGroceries", "items");
        int toBuy = 0;
        for (int i = 0; i < groceries.length(); i++) {
            JSONObject g = groceries.optJSONObject(i);
            if (g != null && !g.optBoolean("purchased", false)) toBuy++;
        }
        statGrocery.setText(String.valueOf(toBuy));

        // Planner
        JSONArray meals = readArray("RecipeMatePlanner", "meals");
        statPlanner.setText(String.valueOf(meals.length()));

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        StringBuilder todayList = new StringBuilder();
        String nextDate = null;
        String nextText = null;

        for (int i = 0; i < meals.length(); i++) {
            JSONObject m = meals.optJSONObject(i);
            if (m == null) continue;
            String date = m.optString("date", "");
            String line = m.optString("type", "") + ": " + m.optString("name", "");

            if (date.equals(today)) {
                if (todayList.length() > 0) todayList.append("\n");
                todayList.append("🍽 ").append(line);
            } else if (date.compareTo(today) > 0
                    && (nextDate == null || date.compareTo(nextDate) < 0)) {
                nextDate = date;
                nextText = line;
            }
        }

        if (todayList.length() > 0) {
            todayMealText.setText("Today's meals\n" + todayList);
        } else if (nextDate != null) {
            todayMealText.setText("Nothing planned today.\nNext: " + nextText
                    + " on " + nextDate);
        } else {
            todayMealText.setText("No meals planned yet. Open the Planner to add one.");
        }
    }
}