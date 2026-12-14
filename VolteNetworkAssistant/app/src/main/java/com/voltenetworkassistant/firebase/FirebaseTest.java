package com.voltenetworkassistant.firebase;



import android.os.Build;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;


import java.util.HashMap;
import java.util.Map;


public class FirebaseTest {

    private static final String TAG = "FirebaseRTDBTest";

    // Yahan Firebase Console ka actual Database URL paste karein.
    private static final String DATABASE_URL =
            "https://voltenetworkassistant-default-rtdb.firebaseio.com/";

    public static void testConnection() {

        FirebaseAuth.getInstance()
                .signInAnonymously()
                .addOnSuccessListener(authResult -> {

                    String uid = authResult.getUser().getUid();

                    Log.d("FirebaseTest", "Auth SUCCESS. UID: " + uid);

                    DatabaseReference reference =
                            FirebaseDatabase.getInstance()
                                    .getReference("five_g_detection_issues");

                    Map<String, Object> data = new HashMap<>();
                    data.put("deviceModel", Build.MODEL);
                    data.put("testStatus", "SUCCESS");
                    data.put("timestamp", System.currentTimeMillis());

                    reference.push().setValue(data)
                            .addOnSuccessListener(unused ->
                                    Log.d("FirebaseTest", "Database upload SUCCESS"))
                            .addOnFailureListener(error ->
                                    Log.e("FirebaseTest", "Database upload FAILED", error));
                })
                .addOnFailureListener(error ->
                        Log.e("FirebaseTest", "Authentication FAILED", error));
    }
}
