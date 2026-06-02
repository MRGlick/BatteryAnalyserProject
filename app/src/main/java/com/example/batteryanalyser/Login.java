package com.example.batteryanalyser;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class Login extends AppCompatActivity {

    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_login);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.loginMain), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        System.out.println("Created window and stuff.");


        if (auth.getCurrentUser() != null) {
            startActivity(new Intent(Login.this, MainActivity.class));
            System.out.println("Going to main activity.");
            finish();
        }

        Button login_button = findViewById(R.id.btnLogin);

        login_button.setOnClickListener((v) -> {

            TextInputEditText email_field = findViewById(R.id.loginEmail);
            TextInputEditText pw_field = findViewById(R.id.loginPassword);
            TextView error_box = findViewById(R.id.errorTextView);

            String email = email_field.getText() != null? email_field.getText().toString() : "";
            String pw = pw_field.getText() != null? pw_field.getText().toString() : "";


            try {
                MyUtil.checkEmailValidity(email);
                MyUtil.checkPasswordValidity(pw);

                // happy path
                login(email, pw);
            } catch (Exception e) {
                error_box.setText(e.getMessage());
            }
        });

        MaterialButton sign_in_with_google_button = findViewById(R.id.btnGoogleLogin);

        sign_in_with_google_button.setOnClickListener((v) -> googleLogin());


        TextView sign_up_link = findViewById(R.id.tvGoToSignUp);

        sign_up_link.setOnClickListener((v) -> {
            startActivity(new Intent(Login.this, Signup.class));
            finish();
        });

        System.out.println("finished on create.");


    }

    private void login(String email, String password) {
        auth.signInWithEmailAndPassword(email, password).addOnCompleteListener((t) -> {
           if (t.isSuccessful()) {
               startActivity(new Intent(Login.this, MainActivity.class));
               finish();
           } else {
               String error = t.getException() != null ? t.getException().getMessage() : "Signup failed for an unknown reason.";
               if (error != null)
                   Snackbar.make(findViewById(R.id.loginMain), error, Snackbar.LENGTH_LONG).show();
           }
        });
    }

    private void googleLogin() {

        CredentialManager credentialManager = CredentialManager.create(this);

        // 1. Set up the Google ID request
        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false) // Shows all Google accounts, not just previous ones
                .setServerClientId(getString(R.string.default_web_client_id))
                .build();

        // 2. Wrap it in a General Credential Request
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();


        // 3. Launch the "Bottom Sheet" picker
        credentialManager.getCredentialAsync(this, request, null, Runnable::run,
            new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                @Override
                public void onResult(GetCredentialResponse result) {
                    loginWithCredentialResponse(result);
                }

                @Override
                public void onError(GetCredentialException e) {
                    Snackbar.make(findViewById(R.id.loginMain), "Error: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
                }
            });
    }

    private void loginWithCredentialResponse(GetCredentialResponse result) {
        try {
            GoogleIdTokenCredential credential = GoogleIdTokenCredential.createFrom(result.getCredential().getData());

            String idToken = credential.getIdToken();

            AuthCredential auth_credential = GoogleAuthProvider.getCredential(idToken, null);
            auth.signInWithCredential(auth_credential).addOnCompleteListener((t) -> {
                if (!t.isSuccessful()) {
                    Snackbar.make(findViewById(R.id.loginMain), "Couldn't finish google sign in: " + t.getException().getMessage(), Snackbar.LENGTH_LONG).show();
                    return;
                }

                addUserIfNew(credential);

            });
        } catch (Exception e) {
            Snackbar.make(findViewById(R.id.loginMain), "Exception in sign in: " + e.getMessage(), Snackbar.LENGTH_LONG).show();
        }
    }

    private void addUserIfNew(GoogleIdTokenCredential credential) {
        // Since the user may or may not be signed up already, we have to check for existence within the database
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String uid = auth.getUid();


        db.collection("users").document(uid).get().addOnCompleteListener((t2) -> {
            if (!t2.isSuccessful() || t2.getResult().exists()) {
                startActivity(new Intent(Login.this, MainActivity.class));
                finish();
                return;
            }
            // add the user into the database
            Map<String, Object> doc = new HashMap<>();

            String email = credential.getId();
            String name = credential.getDisplayName();
            doc.put("name", name);
            doc.put("email", email);
            doc.put("createdAt", FieldValue.serverTimestamp());

            db.collection("users").document(uid).set(doc).addOnCompleteListener((t3) -> {

                if (!t3.isSuccessful()) {
                    Snackbar.make(findViewById(R.id.loginMain), "Couldn't save user in database: " + t3.getException().getMessage(), Snackbar.LENGTH_LONG).show();
                    return;
                }
                startActivity(new Intent(Login.this, MainActivity.class));
                finish();
            });
        });
    }
}