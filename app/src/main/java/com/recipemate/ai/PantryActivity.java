package com.recipemate.ai;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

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

    // ---------- Expiry helper ----------

    private long daysUntil(String date) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            Date exp = f.parse(date);
            Calendar t = Calendar.getInstance();
            t.set(Calendar.HOUR_OF_DAY, 0);
            t.set(Calendar.MINUTE, 0);
            t.set(Calendar.SECOND, 0);
            t.set(Calendar.MILLISECOND, 0);
            return Math.round((exp.getTime() - t.getTimeInMillis()) / 86400000.0);
        } catch (Exception e) {
            return Long.MAX_VALUE;
        }
    }

    // ---------- Add / Edit dialog ----------

    private void showIngredientDialog(int position) {

        final String[] expiry = {""};

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(45, 15, 45, 5);

        EditText nameInput = new EditText(this);
        nameInput.setHint("Ingredient name");
        nameInput.setSingleLine(true);

        EditText quantityInput = new EditText(this);
        quantityInput.setHint("Quantity (e.g. 2 kg, 5 pieces)");
        quantityInput.setSingleLine(true);

        Button expiryButton = new Button(this);
        expiryButton.setAllCaps(false);
        expiryButton.setText("Expiry date (optional)");

        Button clearExpiry = new Button(this);
        clearExpiry.setAllCaps(false);
        clearExpiry.setText("Clear expiry date");
        clearExpiry.setVisibility(View.GONE);

        form.addView(nameInput);
        form.addView(quantityInput);
        form.addView(expiryButton);
        form.addView(clearExpiry);

        if (position >= 0) {
            try {
                JSONObject item = ingredients.getJSONObject(position);
                nameInput.setText(item.getString("name"));
                quantityInput.setText(item.getString("quantity"));
                expiry[0] = item.optString("expiry", "");
                if (!expiry[0].isEmpty()) {
                    expiryButton.setText("Expires: " + expiry[0]);
                    clearExpiry.setVisibility(View.VISIBLE);
                }
            } catch (Exception ignored) {
            }
        }

        expiryButton.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new DatePickerDialog(this, (view, y, m, d) -> {
                expiry[0] = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
                expiryButton.setText("Expires: " + expiry[0]);
                clearExpiry.setVisibility(View.VISIBLE);
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH),
                    c.get(Calendar.DAY_OF_MONTH)).show();
        });

        clearExpiry.setOnClickListener(v -> {
            expiry[0] = "";
            expiryButton.setText("Expiry date (optional)");
            clearExpiry.setVisibility(View.GONE);
        });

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
                            if (!expiry[0].isEmpty()) {
                                item.put("expiry", expiry[0]);
                            }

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

    // ---------- Display ----------

    private void displayIngredients() {

        pantryContainer.removeAllViews();

        int count = ingredients.length();

        int soon = 0;
        for (int i = 0; i < count; i++) {
            JSONObject it = ingredients.optJSONObject(i);
            if (it == null) continue;
            String e = it.optString("expiry", "");
            if (!e.isEmpty() && daysUntil(e) <= 3) soon++;
        }

        String countText = count + (count == 1
                ? " ingredient saved" : " ingredients saved");
        if (soon > 0) countText += "  •  " + soon + " expiring soon";
        ingredientCount.setText(countText);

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

                String exp = item.optString("expiry", "");
                if (!exp.isEmpty()) {
                    long days = daysUntil(exp);
                    TextView ex = new TextView(this);
                    ex.setTextSize(12);
                    ex.setTypeface(null, android.graphics.Typeface.BOLD);

                    if (days < 0) {
                        ex.setText("⚠ Expired on " + exp);
                        ex.setTextColor(0xFFB64D43);
                    } else if (days == 0) {
                        ex.setText("⚠ Expires today");
                        ex.setTextColor(0xFFB64D43);
                    } else if (days <= 3) {
                        ex.setText("⏳ Expires in " + days
                                + (days == 1 ? " day" : " days"));
                        ex.setTextColor(
                                ContextCompat.getColor(this, R.color.orange));
                    } else {
                        ex.setText("Expires " + exp + " (" + days + " days)");
                        ex.setTextColor(
                                ContextCompat.getColor(this, R.color.text_gray));
                        ex.setTypeface(null, android.graphics.Typeface.NORMAL);
                    }
                    details.addView(ex);
                }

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