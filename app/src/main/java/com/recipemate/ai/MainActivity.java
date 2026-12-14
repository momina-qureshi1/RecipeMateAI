package com.recipemate.ai;

import android.content.Intent;
import android.os.Bundle;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        EdgeFix.apply(this);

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
}