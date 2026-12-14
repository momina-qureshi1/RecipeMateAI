package com.recipemate.ai;

import android.app.DatePickerDialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class PlannerActivity extends AppCompatActivity {

    private static final String PREFS = "RecipeMatePlanner";
    private static final String KEY = "meals";
    private static final String[] TYPES = {"Breakfast", "Lunch", "Dinner", "Snack"};

    static class Meal {
        String name, date, type;
        Meal(String n, String d, String t) { name = n; date = d; type = t; }
    }

    private EditText mealNameInput;
    private Button dateButton, saveMealButton, cancelEditButton;
    private Spinner mealTypeSpinner;
    private TextView plannerCountText, emptyText, formTitle;
    private LinearLayout mealsContainer;
    private ScrollView plannerScroll;

    private final List<Meal> meals = new ArrayList<>();
    private String selectedDate = "";
    private int editingIndex = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_planner);
        EdgeFix.apply(this);

        mealNameInput = findViewById(R.id.mealNameInput);
        dateButton = findViewById(R.id.dateButton);
        saveMealButton = findViewById(R.id.saveMealButton);
        cancelEditButton = findViewById(R.id.cancelEditButton);
        mealTypeSpinner = findViewById(R.id.mealTypeSpinner);
        plannerCountText = findViewById(R.id.plannerCountText);
        emptyText = findViewById(R.id.emptyText);
        formTitle = findViewById(R.id.formTitle);
        mealsContainer = findViewById(R.id.mealsContainer);
        plannerScroll = findViewById(R.id.plannerScroll);

        mealTypeSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, TYPES));

        findViewById(R.id.backButton).setOnClickListener(v -> finish());
        dateButton.setOnClickListener(v -> pickDate());
        saveMealButton.setOnClickListener(v -> saveMeal());
        cancelEditButton.setOnClickListener(v -> resetForm());

        loadMeals();
        render();
        CloudSync.pull("planner", json -> {
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY, json).apply();
            loadMeals();
            render();
        });
    }

    private void pickDate() {
        Calendar c = Calendar.getInstance();
        new DatePickerDialog(this, (view, y, m, d) -> {
            selectedDate = String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d);
            dateButton.setText(selectedDate);
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void saveMeal() {
        String name = mealNameInput.getText().toString().trim();
        if (name.isEmpty()) {
            mealNameInput.setError("Enter a meal name");
            return;
        }
        if (selectedDate.isEmpty()) {
            Toast.makeText(this, "Please select a date", Toast.LENGTH_SHORT).show();
            return;
        }
        String type = TYPES[mealTypeSpinner.getSelectedItemPosition()];

        if (editingIndex >= 0) {
            Meal m = meals.get(editingIndex);
            m.name = name;
            m.date = selectedDate;
            m.type = type;
            Toast.makeText(this, "Meal updated", Toast.LENGTH_SHORT).show();
        } else {
            meals.add(new Meal(name, selectedDate, type));
            Toast.makeText(this, "Meal added", Toast.LENGTH_SHORT).show();
        }
        sortMeals();
        persist();
        resetForm();
        render();
    }

    private void startEdit(int index) {
        Meal m = meals.get(index);
        editingIndex = index;
        mealNameInput.setText(m.name);
        selectedDate = m.date;
        dateButton.setText(m.date);
        mealTypeSpinner.setSelection(Arrays.asList(TYPES).indexOf(m.type));
        formTitle.setText("Edit meal");
        saveMealButton.setText("Update Meal");
        cancelEditButton.setVisibility(View.VISIBLE);
        plannerScroll.smoothScrollTo(0, 0);
    }

    private void confirmDelete(int index) {
        new AlertDialog.Builder(this)
                .setTitle("Delete meal?")
                .setMessage(meals.get(index).name)
                .setPositiveButton("Delete", (d, w) -> {
                    meals.remove(index);
                    persist();
                    resetForm();
                    render();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void resetForm() {
        editingIndex = -1;
        selectedDate = "";
        mealNameInput.setText("");
        mealNameInput.setError(null);
        dateButton.setText("Select date");
        mealTypeSpinner.setSelection(0);
        formTitle.setText("Add a meal");
        saveMealButton.setText("Add Meal");
        cancelEditButton.setVisibility(View.GONE);
    }

    private void sortMeals() {
        Collections.sort(meals, (a, b) -> {
            int c = a.date.compareTo(b.date);
            if (c != 0) return c;
            return Arrays.asList(TYPES).indexOf(a.type) - Arrays.asList(TYPES).indexOf(b.type);
        });
    }

    private void render() {
        mealsContainer.removeAllViews();
        int n = meals.size();
        plannerCountText.setText(n + (n == 1 ? " meal planned" : " meals planned"));
        emptyText.setVisibility(n == 0 ? View.VISIBLE : View.GONE);

        for (int i = 0; i < n; i++) {
            final int index = i;
            Meal m = meals.get(i);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(10));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(ContextCompat.getColor(this, R.color.white));
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), ContextCompat.getColor(this, R.color.light_sage));
            card.setBackground(bg);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.setMargins(0, 0, 0, dp(10));
            card.setLayoutParams(lp);

            TextView title = new TextView(this);
            title.setText(m.name);
            title.setTextSize(17);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            title.setTextColor(ContextCompat.getColor(this, R.color.text_dark));

            TextView sub = new TextView(this);
            sub.setText(m.type + "  •  " + m.date);
            sub.setTextSize(14);
            sub.setTextColor(ContextCompat.getColor(this, R.color.text_gray));

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(8), 0, 0);

            Button edit = smallButton("Edit", R.color.sage);
            edit.setOnClickListener(v -> startEdit(index));
            Button del = smallButton("Delete", R.color.orange);
            del.setOnClickListener(v -> confirmDelete(index));
            row.addView(edit);
            row.addView(del);

            card.addView(title);
            card.addView(sub);
            card.addView(row);
            mealsContainer.addView(card);
        }
    }

    private Button smallButton(String text, int colorRes) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(ContextCompat.getColor(this, R.color.white));
        b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, colorRes)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
        lp.setMargins(0, 0, dp(8), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private void persist() {
        try {
            JSONArray arr = new JSONArray();
            for (Meal m : meals) {
                JSONObject o = new JSONObject();
                o.put("name", m.name);
                o.put("date", m.date);
                o.put("type", m.type);
                arr.put(o);
            }
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply();
            CloudSync.push("planner", arr.toString());
        } catch (Exception e) {
            Toast.makeText(this, "Could not save meals", Toast.LENGTH_SHORT).show();
        }
    }

    private void loadMeals() {
        meals.clear();
        try {
            SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
            JSONArray arr = new JSONArray(sp.getString(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                meals.add(new Meal(o.getString("name"), o.getString("date"), o.getString("type")));
            }
            sortMeals();
        } catch (Exception e) {
            meals.clear();
        }
    }
}