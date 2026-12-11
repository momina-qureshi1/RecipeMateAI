package com.recipemate.ai;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class CloudSync {

    public interface OnData {
        void onData(String json);
    }

    public static void push(String feature, String json) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("json", json);
        data.put("updated", System.currentTimeMillis());
        FirebaseFirestore.getInstance()
                .collection("users").document(u.getUid())
                .collection("data").document(feature)
                .set(data);
    }

    public static void pull(String feature, OnData callback) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return;
        FirebaseFirestore.getInstance()
                .collection("users").document(u.getUid())
                .collection("data").document(feature)
                .get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists() && doc.getString("json") != null) {
                        callback.onData(doc.getString("json"));
                    }
                });
    }

    public static void syncDown(Activity act, String prefsName, String key, String feature) {
        FirebaseUser u = FirebaseAuth.getInstance().getCurrentUser();
        if (u == null) return;
        FirebaseFirestore.getInstance()
                .collection("users").document(u.getUid())
                .collection("data").document(feature)
                .get()
                .addOnSuccessListener(doc -> {
                    if (act.isFinishing() || act.isDestroyed()) return;
                    SharedPreferences sp = act.getSharedPreferences(prefsName, Context.MODE_PRIVATE);
                    String local = sp.getString(key, "[]");
                    String cloud = doc.exists() ? doc.getString("json") : null;
                    if (cloud != null && !cloud.equals(local)) {
                        sp.edit().putString(key, cloud).apply();
                        act.recreate();
                    } else if (cloud == null && !local.equals("[]")) {
                        push(feature, local);
                    }
                });
    }
}