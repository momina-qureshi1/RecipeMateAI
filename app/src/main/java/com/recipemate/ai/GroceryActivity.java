
package com.recipemate.ai;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

public class GroceryActivity extends AppCompatActivity {

    private LinearLayout groceryContainer;
    private TextView emptyGrocery, groceryCount;
    private JSONArray groceries;

    private final String PREFS = "RecipeMateGroceries";
    private final String KEY = "items";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_grocery);
        EdgeFix.apply(this);

        groceryContainer = findViewById(R.id.groceryContainer);
        emptyGrocery = findViewById(R.id.emptyGrocery);
        groceryCount = findViewById(R.id.groceryCount);

        findViewById(R.id.backButton).setOnClickListener(v -> finish());

        findViewById(R.id.addGroceryButton)
                .setOnClickListener(v -> showGroceryDialog(-1));

        loadGroceries();
        displayGroceries();

        CloudSync.syncDown(this, PREFS, KEY, "grocery");
    }

    private void loadGroceries() {
        String saved = getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString(KEY, "[]");

        try {
            groceries = new JSONArray(saved);
        } catch (Exception e) {
            groceries = new JSONArray();
        }
    }

    private void saveGroceries() {
        getSharedPreferences(PREFS, MODE_PRIVATE)
                .edit()
                .putString(KEY, groceries.toString())
                .apply();
        CloudSync.push("grocery", groceries.toString());
    }

    private void showGroceryDialog(int position) {

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(40, 10, 40, 5);

        EditText nameInput = new EditText(this);
        nameInput.setHint("Grocery item");

        EditText quantityInput = new EditText(this);
        quantityInput.setHint("Quantity (e.g. 2 kg, 3 pieces)");

        form.addView(nameInput);
        form.addView(quantityInput);

        if (position >= 0) {
            try {
                JSONObject item = groceries.getJSONObject(position);
                nameInput.setText(item.getString("name"));
                quantityInput.setText(item.getString("quantity"));
            } catch (Exception ignored) {
            }
        }

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(position == -1 ? "Add Grocery" : "Edit Grocery")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(position == -1 ? "Add" : "Save", null)
                .create();

        dialog.setOnShowListener(d ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                        .setOnClickListener(view -> {

                            String name = nameInput.getText().toString().trim();
                            String quantity = quantityInput.getText().toString().trim();

                            if (name.isEmpty()) {
                                nameInput.setError("Enter item name");
                                return;
                            }

                            if (quantity.isEmpty()) {
                                quantityInput.setError("Enter quantity");
                                return;
                            }

                            try {
                                boolean purchased = false;

                                if (position >= 0) {
                                    purchased = groceries
                                            .getJSONObject(position)
                                            .optBoolean("purchased", false);
                                }

                                JSONObject item = new JSONObject();
                                item.put("name", name);
                                item.put("quantity", quantity);
                                item.put("purchased", purchased);

                                if (position == -1) {
                                    groceries.put(item);
                                } else {
                                    groceries.put(position, item);
                                }

                                saveGroceries();
                                displayGroceries();
                                dialog.dismiss();

                                Toast.makeText(this, "Grocery list updated!",
                                        Toast.LENGTH_SHORT).show();

                            } catch (Exception e) {
                                Toast.makeText(this, "Something went wrong",
                                        Toast.LENGTH_SHORT).show();
                            }
                        }));

        dialog.show();
    }

    private void togglePurchased(int position, boolean checked) {
        try {
            groceries.getJSONObject(position).put("purchased", checked);
            saveGroceries();
            displayGroceries();
        } catch (Exception ignored) {
        }
    }

    private void deleteGrocery(int position) {
        new AlertDialog.Builder(this)
                .setTitle("Delete Item")
                .setMessage("Remove this item from your grocery list?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    groceries.remove(position);
                    saveGroceries();
                    displayGroceries();
                    Toast.makeText(this, "Item deleted",
                            Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void displayGroceries() {

        groceryContainer.removeAllViews();

        int count = groceries.length();
        int purchasedCount = 0;

        for (int i = 0; i < count; i++) {
            if (groceries.optJSONObject(i) != null &&
                    groceries.optJSONObject(i).optBoolean("purchased", false)) {
                purchasedCount++;
            }
        }

        groceryCount.setText(count + " items • " +
                purchasedCount + " purchased");

        emptyGrocery.setVisibility(
                count == 0 ? TextView.VISIBLE : TextView.GONE);

        for (int i = 0; i < count; i++) {

            final int position = i;

            try {
                JSONObject item = groceries.getJSONObject(i);

                LinearLayout card = new LinearLayout(this);
                card.setOrientation(LinearLayout.VERTICAL);
                card.setPadding(14, 12, 14, 12);
                card.setBackgroundColor(
                        ContextCompat.getColor(this, R.color.white));

                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);

                CheckBox checkBox = new CheckBox(this);
                checkBox.setChecked(item.optBoolean("purchased", false));
                checkBox.setText(item.getString("name"));
                checkBox.setTextSize(15);
                checkBox.setTextColor(
                        ContextCompat.getColor(this, R.color.dark_green));

                LinearLayout.LayoutParams checkParams =
                        new LinearLayout.LayoutParams(0,
                                LinearLayout.LayoutParams.WRAP_CONTENT, 1);

                TextView quantity = new TextView(this);
                quantity.setText(item.getString("quantity"));
                quantity.setTextSize(13);
                quantity.setTextColor(
                        ContextCompat.getColor(this, R.color.text_gray));

                Button edit = new Button(this);
                edit.setText("Edit");
                edit.setTextSize(10);
                edit.setOnClickListener(
                        view -> showGroceryDialog(position));

                Button delete = new Button(this);
                delete.setText("Delete");
                delete.setTextSize(10);
                delete.setTextColor(0xFFB64D43);
                delete.setOnClickListener(
                        view -> deleteGrocery(position));

                checkBox.setOnCheckedChangeListener(
                        (buttonView, isChecked) ->
                                togglePurchased(position, isChecked));

                row.addView(checkBox, checkParams);
                row.addView(edit);
                row.addView(delete);

                card.addView(row);
                card.addView(quantity);

                LinearLayout.LayoutParams params =
                        new LinearLayout.LayoutParams(
                                LinearLayout.LayoutParams.MATCH_PARENT,
                                LinearLayout.LayoutParams.WRAP_CONTENT);

                params.setMargins(0, 0, 0, 12);
                groceryContainer.addView(card, params);

            } catch (Exception ignored) {
            }
        }
    }
}
