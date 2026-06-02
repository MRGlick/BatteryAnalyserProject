package com.example.batteryanalyser;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class Signup extends AppCompatActivity {

    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_signup);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });


        Button signup_button = findViewById(R.id.btnSignUp);
        signup_button.setOnClickListener((v) -> {

            TextInputEditText name_field = findViewById(R.id.editName);
            String name = name_field.getText() != null? name_field.getText().toString() : "";
            TextInputEditText email_field = findViewById(R.id.editEmail);
            String email = email_field.getText() != null? email_field.getText().toString() : "";
            TextInputEditText pw_field = findViewById(R.id.editPassword);
            String pw = pw_field.getText() != null? pw_field.getText().toString() : "";
            TextView error_box = findViewById(R.id.errorTextView);

            try {
                MyUtil.checkNameValidity(name);
                MyUtil.checkEmailValidity(email);
                MyUtil.checkPasswordValidity(pw);
                // happy path
                error_box.setText("");

                signup_button.setEnabled(false);

                signUp(name, email, pw);


            } catch(Exception e) {
                error_box.setText(e.getMessage());
            }
        });


    }



    private void signUp(String name, String email, String password) {
        auth.createUserWithEmailAndPassword(email, password).addOnCompleteListener((task) -> {
            if (task.isSuccessful()) {
                String uid = auth.getCurrentUser().getUid();

                // create the document (the object we'll store in the database)
                Map<String, Object> doc = new HashMap<>();
                doc.put("name", name);
                doc.put("email", email);
                doc.put("createdAt", FieldValue.serverTimestamp());

                // usage: db.collection(the collection).document(user id).set(to the value i want)
                db.collection("users").document(uid)
                        .set(doc)
                        .addOnSuccessListener(aVoid -> {

                            startActivity(new Intent(Signup.this, MainActivity.class));
                            finish();
                        })
                        .addOnFailureListener(e -> {
                            Snackbar.make(findViewById(R.id.main), "Firestore Error: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                        });

            } else {
                String error = task.getException() != null ? task.getException().getMessage() : "Signup failed for an unknown reason.";
                if (error != null)
                    Snackbar.make(findViewById(R.id.main), error, Snackbar.LENGTH_LONG).show();
            }
        });
    }
}