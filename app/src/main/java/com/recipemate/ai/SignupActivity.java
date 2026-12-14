
package com.recipemate.ai;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class SignupActivity extends AppCompatActivity {

    private EditText nameInput, emailInput;
    private EditText passwordInput, confirmPasswordInput;
    private Button signupButton;

    private FirebaseAuth auth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);
        EdgeFix.apply(this);

        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        nameInput = findViewById(R.id.nameInput);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmPasswordInput = findViewById(R.id.confirmPasswordInput);

        signupButton = findViewById(R.id.signupButton);

        TextView goToLogin = findViewById(R.id.goToLogin);

        signupButton.setOnClickListener(v -> registerUser());

        goToLogin.setOnClickListener(v -> finish());
    }

    private void registerUser() {

        String name = nameInput.getText().toString().trim();
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        String confirm = confirmPasswordInput.getText().toString();

        if (name.isEmpty()) {
            nameInput.setError("Enter your name");
            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            return;
        }

        if (password.length() < 6) {
            passwordInput.setError("Minimum 6 characters required");
            return;
        }

        if (!password.equals(confirm)) {
            confirmPasswordInput.setError("Passwords do not match");
            return;
        }

        signupButton.setEnabled(false);
        signupButton.setText("Creating account...");

        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {

                    if (task.isSuccessful()) {

                        String uid = auth.getCurrentUser().getUid();

                        Map<String, Object> user = new HashMap<>();
                        user.put("name", name);
                        user.put("email", email);
                        user.put("createdAt",
                                System.currentTimeMillis());

                        db.collection("users")
                                .document(uid)
                                .set(user)
                                .addOnSuccessListener(unused -> {
                                    Toast.makeText(this,
                                            "Account created successfully!",
                                            Toast.LENGTH_SHORT).show();

                                    Intent intent = new Intent(
                                            this, MainActivity.class);

                                    intent.setFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK |
                                                    Intent.FLAG_ACTIVITY_CLEAR_TASK);

                                    startActivity(intent);
                                    finish();
                                })
                                .addOnFailureListener(e -> {
                                    signupButton.setEnabled(true);
                                    signupButton.setText("Create Account");
                                    Toast.makeText(this,
                                            "Profile save failed: " + e.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                });

                    } else {
                        signupButton.setEnabled(true);
                        signupButton.setText("Create Account");

                        Toast.makeText(this,
                                "Registration failed: " +
                                        (task.getException() != null
                                                ? task.getException().getMessage()
                                                : "Please try again"),
                                Toast.LENGTH_LONG).show();
                    }
                });
    }
}
