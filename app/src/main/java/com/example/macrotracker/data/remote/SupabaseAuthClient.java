package com.example.macrotracker.data.remote;

import android.util.Log;

import androidx.annotation.NonNull;

import com.example.macrotracker.data.AuthCallback;
import com.example.macrotracker.data.RepoCallback;
import com.example.macrotracker.BuildConfig;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl; //
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class SupabaseAuthClient {

    //reusable OkHttpClient
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30,TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final String SUPABASE_URL = BuildConfig.SUPABASE_URL;

    public void signUp(String email, String password, AuthCallback callback) {
        try {
            Log.d("AuthTest", "Inside signUp try block");
            JSONObject requestJson = new JSONObject()
                    .put("email", email)
                    .put("password", password);

            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            Request request = new Request.Builder()
                    .url(SUPABASE_URL + "/auth/v1/signup")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(body)
                    .build();

            Log.d("AuthTest", "Request built, URL: " + request.url());

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    callback.onError(e);
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if(!response.isSuccessful()) {
                        callback.onError(new IOException("Signup failed: " + response.code()));
                        return;
                    }
                    String responseBody = response.body() !=null ? response.body().string() : null;
                    if(responseBody == null) {
                        callback.onError(new IOException("Empty response body"));
                        return;
                    }

                    // parsing could fail independently
                    try{
                        JSONObject json = new JSONObject(responseBody);
                        String accessToken = json.getString("access_token");
                        String refreshToken = json.getString ("refresh_token");
                        callback.onSuccess(accessToken,refreshToken);
                    } catch (Exception parseError) {
                        callback.onError(parseError);
                    }
                }
            });

            Log.d("AuthTest", "enqueue() called");

        } catch (Exception e) {
            callback.onError(e);
        }
    }

    public void signIn(String email, String password, AuthCallback callback) {
        try{
            JSONObject requestJson = new JSONObject()
                    .put("email", email)
                    .put("password", password);

            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            Request request = new Request.Builder()
                    .url(SUPABASE_URL + "/auth/v1/token?grant_type=password")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    callback.onError(e);
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        callback.onError(new IOException("Signup failed: " + response.code()));
                        return;
                    }
                    String responseBody = response.body() != null ? response.body().string() : null;
                    if (responseBody == null) {
                        callback.onError(new IOException("Empty response body"));
                        return;
                    }
                    try {
                        JSONObject json = new JSONObject(responseBody);
                        callback.onSuccess(json.getString("access_token"), json.getString("refresh_token"));
                    } catch (Exception parseError) {
                        callback.onError(parseError);
                    }
                }
            });
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    public void refreshSession(String refreshToken, AuthCallback callback) {
        try {
            JSONObject requestJson = new JSONObject()
                    .put("refresh_token", refreshToken);

            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            Request request = new Request.Builder()
                    .url(SUPABASE_URL + "/auth/v1/token?grant_type=refresh_token")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    callback.onError(e);
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    if (!response.isSuccessful()) {
                        callback.onError(new IOException("Refresh failed: " + response.code()));
                        return;
                    }
                    String responseBody = response.body() != null ? response.body().string() : null;
                    if (responseBody == null) {
                        callback.onError(new IOException("Empty response body"));
                        return;
                    }
                    try {
                        JSONObject json = new JSONObject(responseBody);
                        callback.onSuccess(json.getString("access_token"), json.getString("refresh_token"));
                    } catch (Exception parseError) {
                        callback.onError(parseError);
                    }
                }
            });
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    public void signOut(String accessToken, AuthCallback callback) {
        Request request = new Request.Builder()
                .url(SUPABASE_URL + "/auth/v1/logout")
                .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .addHeader("Authorization", "Bearer " + accessToken)
                .post(RequestBody.create(new byte[0], null))
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                callback.onError(e);
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) {
                // logout succeeds or token was already invalid either way
                callback.onSuccess(null, null);
            }
        });
    }

    // Social Login
    // URL to open in the system browser
    public String buildOAuthUrl(String provider, String redirectTo, String codeChallenge) {
        return HttpUrl.parse(SUPABASE_URL + "/auth/v1/authorize").newBuilder()
                .addQueryParameter("provider", provider)
                .addQueryParameter("redirect_to", redirectTo)
                .addQueryParameter("code_challenge", codeChallenge)
                .addQueryParameter("code_challenge_method", "s256")
                .build()
                .toString();
    }

    public void exchangeAuthCode(String authCode, String codeVerifier, AuthCallback callback) {
        try {
            JSONObject requestJson = new JSONObject()
                    .put("auth_code", authCode)
                    .put("code_verifier", codeVerifier);

            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            Request request = new Request.Builder()
                    .url(SUPABASE_URL + "/auth/v1/token?grant_type=pkce")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(@NonNull Call call, @NonNull IOException e) {
                    callback.onError(e);
                }

                @Override
                public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                    try (Response r = response) {
                        if (!r.isSuccessful()) {
                            callback.onError(new IOException("OAuth exchange failed: " + r.code()));
                            return;
                        }
                        String responseBody = r.body() != null ? r.body().string() : null;
                        if (responseBody == null) {
                            callback.onError(new IOException("Empty response body"));
                            return;
                        }
                        try {
                            JSONObject json = new JSONObject(responseBody);
                            callback.onSuccess(json.getString("access_token"), json.getString("refresh_token"));
                        } catch (Exception parseError) {
                            callback.onError(parseError);
                        }
                    }
                }
            });
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    // Forgot Password
    public void requestPasswordRecovery(String email, String redirectTo, String codeChallenge,
                                        RepoCallback<Void> callback) {
        try {
            JSONObject requestJson = new JSONObject()
                    .put("email", email)
                    .put("code_challenge", codeChallenge)
                    .put("code_challenge_method", "s256");

            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            HttpUrl url = HttpUrl.parse(SUPABASE_URL + "/auth/v1/recover").newBuilder()
                    .addQueryParameter("redirect_to", redirectTo)
                    .build();

            Request request = new Request.Builder()
                    .url(url)
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .post(body)
                    .build();

            enqueueUnit(request, "Recovery request failed", callback);
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    // Use short-lived recovery session's access token
    public void updatePassword(String accessToken, String newPassword, RepoCallback<Void> callback) {
        try {
            JSONObject requestJson = new JSONObject().put("password", newPassword);

            RequestBody body = RequestBody.create(requestJson.toString(), JSON);

            Request request = new Request.Builder()
                    .url(SUPABASE_URL + "/auth/v1/user")
                    .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                    .addHeader("Authorization", "Bearer " + accessToken)
                    .put(body)
                    .build();

            enqueueUnit(request, "Password update failed", callback);
        } catch (Exception e) {
            callback.onError(e);
        }
    }

    // For calls where only success/ failure matters.
    private void enqueueUnit(Request request, String errorPrefix, RepoCallback<Void> callback) {
        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                callback.onError(e);
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                try (Response r = response) {
                    if (!r.isSuccessful()) {
                        callback.onError(new IOException(errorPrefix + ": " + r.code()));
                        return;
                    }
                    callback.onSuccess(null);
                }
            }
        });
    }

    public String[] refreshSessionSync(String refreshToken) throws IOException, JSONException {
        JSONObject requestJson = new JSONObject()
                .put("refresh_token", refreshToken);

        RequestBody body = RequestBody.create(requestJson.toString(), JSON);

        Request request = new Request.Builder()
                .url(SUPABASE_URL + "/auth/v1/token?grant_type=refresh_token")
                .addHeader("apikey", BuildConfig.SUPABASE_ANON_KEY)
                .post(body)
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("Refresh failed: " + response.code());
            }
            String responseBody = response.body() != null ? response.body().string() : null;
            if (responseBody == null) {
                throw new IOException("Empty response body");
            }
            JSONObject json = new JSONObject(responseBody);
            return new String[] { json.getString("access_token"), json.getString("refresh_token") };
        }
    }
}