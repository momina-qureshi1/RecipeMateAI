
package com.recipemate.ai;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

public class PantryActivity extends AppCompatActivity {

    private LinearLayout pantryContainer;
    private TextView emptyPantry, ingredientCount;
    private JSONArray ingredients;

    private final String PREFS = "RecipeMatePantry";
    private final String KEY = "ingredients";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_pantry);
        EdgeFix.apply(this);

        pantryContainer = findViewById(R.id.pantryContainer);
        emptyPantry = findViewById(R.id.emptyPantry);
        ingredientCount = findViewById(R.id.ingredientCount);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        findViewById(R.id.addIngredientButton)
                .setOnClickListener(v -> showIngredientDialog(-1));

        loadIngredients();
        displayIngredients();

        CloudSync.syncDown(this, PREFS, KEY, "pantry");
    }

    private void loadIngredients() {
        String saved = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY, "[]");

        try {
            ingredients = new JSONArray(saved);
        } catch (Exception e) {
            ingredients = new JSONArray();
        }
    }

    private void saveIngredients() {
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putString(KEY, ingredients.toString())
                .apply();
        CloudSync.push("pantry", ingredients.toString());
    }

    private void showIngredientDialog(int position) {

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(45, 15, 45, 5);

        EditText nameInput = new EditText(this);
        nameInput.setHint("Ingredient name");
        nameInput.setSingleLine(true);

        EditText quantityInput = new EditText(this);
        quantityInput.setHint("Quantity (e.g. 2 kg, 5 pieces)");
        quantityInput.setSingleLine(true);

        form.addView(nameInput);
        form.addView(quantityInput);

        if (position >= 0) {
            try {
                JSONObject item = ingredients.getJSONObject(position);
                nameInput.setText(item.getString("name"));
                quantityInput.setText(item.getString("quantity"));
            } catch (Exception ignored) {
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(position == -1 ? "Add Ingredient" : "Edit Ingredient")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(position == -1 ? "Add" : "Save", null)
                .create();

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                    .setOnClickListener(view -> {

                        String name = nameInput.getText().toString().trim();
                        String quantity = quantityInput.getText().toString().trim();

                        if (name.isEmpty()) {
                            nameInput.setError("Enter ingredient name");
                            return;
                        }

                        if (quantity.isEmpty()) {
                            quantityInput.setError("Enter quantity");
                            return;
                        }

                        try {
                            JSONObject item = new JSONObject();
                            item.put("name", name);
                            item.put("quantity", quantity);

                            if (position == -1) {
                                ingredients.put(item);
                                Toast.makeText(this, "Ingredient added!",
                                        Toast.LENGTH_SHORT).show();
                            } else {
                                ingredients.put(position, item);
                                Toast.makeText(this, "Ingredient updated!",
                                        Toast.LENGTH_SHORT).show();
                            }

                            saveIngredients();
                            displayIngredients();
                            dialog.dismiss();

                        } catch (Exception e) {
                            Toast.makeText(this, "Something went wrong",
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
        });

        dialog.show();
    }

    private void deleteIngredient(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Ingredient")
                .setMessage("Are you sure you want to delete this ingredient?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    ingredients.remove(position);
                    saveIngredients();
                    displayIngredients();

                    Toast.makeText(this, "Ingredient deleted",
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void displayIngredients() {

        pantryContainer.removeAllViews();

        int count = ingredients.length();

        ingredientCount.setText(count + (count == 1
                ? " ingredient saved" : " ingredients saved"));

        emptyPantry.setVisibility(
                count == 0 ? TextView.VISIBLE : TextView.GONE);

        for (int i = 0; i < count; i++) {

            final int position = i;

            try {
                JSONObject item = ingredients.getJSONObject(i);

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(18, 15, 18, 15);
                card.setBackgroundColor(
                        ContextCompat.getColor(this, R.color.white));

                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setOrientation(LinearLayout.HORIZONTAL);

                LinearLayout details = new LinearLayout(this);
                details.setOrientation(LinearLayout.VERTICAL);

                LinearLayout.LayoutParams detailsParams =
                        new LinearLayout.LayoutParams(
                                0,
                                LinearLayout.LayoutParams.WRAP_CONTENT,
                                1);

                TextView name = new TextView(this);
                name.setText("🥗  " + item.getString("name"));
                name.setTextColor(
                        ContextCompat.getColor(this, R.color.dark_green));
                name.setTextSize(16);
                name.setTypeface(null, android.graphics.Typeface.BOLD);

                TextView quantity = new TextView(this);
                quantity.setText("Quantity: " + item.getString("quantity"));
                quantity.setTextColor(
                        ContextCompat.getColor(this, R.color.text_gray));
                quantity.setTextSize(13);

                details.addView(name);
                details.addView(quantity);

                Button edit = new Button(this);
                edit.setText("Edit");
                edit.setTextSize(11);
                edit.setOnClickListener(
                        view -> showIngredientDialog(position));

                Button delete = new Button(this);
                delete.setText("Delete");
                delete.setTextSize(11);
                delete.setTextColor(0xFFB64D43);
                delete.setOnClickListener(
                        view -> deleteIngredient(position));

                row.addView(details, detailsParams);
                row.addView(edit);
                row.addView(delete);

                card.addView(row);

                LinearLayout.LayoutParams cardParams =
                        new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT);

                cardParams.setMargins(0, 0, 0, 12);
                pantryContainer.addView(card, cardParams);

            } catch (Exception ignored) {
            }
        }
    }
}
