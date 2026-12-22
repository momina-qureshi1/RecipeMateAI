package com.recipemate.ai;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class SplashActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            Class<?> next = FirebaseAuth.getInstance().getCurrentUser() != null
                    ? MainActivity.class
                    : LoginActivity.class;
            startActivity(new Intent(SplashActivity.this, next));
            finish();
        }, 1500);
    }
}