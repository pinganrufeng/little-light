package com.littlelight.xiaoming;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Google account sign-in (Firebase Auth) and cloud storage (Firestore), over plain HTTPS. */
final class Cloud {
    static final String API_KEY = "YOUR_FIREBASE_WEB_API_KEY"  // from google-services.json (current_key);
    static final String WEB_CLIENT_ID = "YOUR_WEB_CLIENT_ID.apps.googleusercontent.com"  // from google-services.json (client_type 3);
    static final String PROJECT = "YOUR_FIREBASE_PROJECT_ID";
    static final String PKG = "com.littlelight.xiaoming";
    static final String CERT = "24749223A1C8D03A5F5D54B06E3DA30E318D6072";
    static final String DOCS = "projects/" + PROJECT + "/databases/(default)/documents/";
    static final String FS = "https://firestore.googleapis.com/v1/";

    static SharedPreferences p(Context c) { return c.getSharedPreferences("cloud", Context.MODE_PRIVATE); }

    static boolean signedIn(Context c) { return !p(c).getString("refresh", "").isEmpty(); }

    static String user(Context c) {
        if (!signedIn(c)) return "";
        try {
            SharedPreferences s = p(c);
            return new JSONObject().put("uid", s.getString("uid", "")).put("email", s.getString("email", ""))
                    .put("name", s.getString("name", "")).toString();
        } catch (Exception e) { return ""; }
    }

    static void signOut(Context c) { p(c).edit().clear().commit(); }

    static final class Resp { int code; String body = ""; }

    static Resp http(String method, String url, String body, String type, String bearer) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(25000);
        con.setRequestMethod(method);
        con.setRequestProperty("X-Android-Package", PKG);
        con.setRequestProperty("X-Android-Cert", CERT);
        if (bearer != null) con.setRequestProperty("Authorization", "Bearer " + bearer);
        if (body != null) {
            con.setDoOutput(true);
            con.setRequestProperty("Content-Type", type);
            try (OutputStream o = con.getOutputStream()) { o.write(body.getBytes(StandardCharsets.UTF_8)); }
        }
        Resp r = new Resp();
        r.code = con.getResponseCode();
        InputStream in = r.code >= 400 ? con.getErrorStream() : con.getInputStream();
        if (in != null) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            r.body = new String(bo.toByteArray(), StandardCharsets.UTF_8);
        }
        con.disconnect();
        return r;
    }

    static String err(Resp r) {
        try {
            JSONObject e = new JSONObject(r.body).optJSONObject("error");
            if (e != null) return r.code + ":" + e.optString("message", e.optString("status"));
        } catch (Exception ignored) { }
        return "http_" + r.code;
    }

    /** Exchange a Google ID token for a Firebase session. */
    static String signInWithGoogle(Context c, String googleIdToken) throws Exception {
        JSONObject b = new JSONObject()
                .put("postBody", "id_token=" + URLEncoder.encode(googleIdToken, "UTF-8") + "&providerId=google.com")
                .put("requestUri", "http://localhost")
                .put("returnIdpCredential", true)
                .put("returnSecureToken", true);
        Resp r = http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:signInWithIdp?key=" + API_KEY,
                b.toString(), "application/json", null);
        if (r.code != 200) throw new Exception(err(r));
        JSONObject j = new JSONObject(r.body);
        p(c).edit()
                .putString("id", j.getString("idToken"))
                .putString("refresh", j.getString("refreshToken"))
                .putLong("exp", System.currentTimeMillis() + Long.parseLong(j.optString("expiresIn", "3600")) * 1000L)
                .putString("uid", j.getString("localId"))
                .putString("email", j.optString("email"))
                .putString("name", j.optString("displayName", j.optString("fullName")))
                .commit();
        return user(c);
    }

    /** A valid Firebase ID token, refreshed when needed. */
    static synchronized String token(Context c) throws Exception {
        SharedPreferences s = p(c);
        if (s.getString("refresh", "").isEmpty()) throw new Exception("signed_out");
        if (s.getLong("exp", 0) - 120000 > System.currentTimeMillis()) return s.getString("id", "");
        Resp r = http("POST", "https://securetoken.googleapis.com/v1/token?key=" + API_KEY,
                "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(s.getString("refresh", ""), "UTF-8"),
                "application/x-www-form-urlencoded", null);
        if (r.code == 400 || r.code == 401 || r.code == 403) { signOut(c); throw new Exception("signed_out"); }
        if (r.code != 200) throw new Exception(err(r));
        JSONObject j = new JSONObject(r.body);
        s.edit().putString("id", j.getString("id_token"))
                .putString("refresh", j.optString("refresh_token", s.getString("refresh", "")))
                .putLong("exp", System.currentTimeMillis() + Long.parseLong(j.optString("expires_in", "3600")) * 1000L)
                .commit();
        return j.getString("id_token");
    }

    private static String jsonField(JSONObject doc) {
        JSONObject f = doc.optJSONObject("fields");
        JSONObject v = f == null ? null : f.optJSONObject("json");
        return v == null ? null : v.optString("stringValue", null);
    }

    /** Everything stored for this account: {plans:{id:plan}, meta:{...}|null}. */
    static JSONObject pull(Context c) throws Exception {
        String t = token(c), uid = p(c).getString("uid", "");
        JSONObject plans = new JSONObject();
        String page = "";
        int guard = 0;
        do {
            Resp r = http("GET", FS + DOCS + "users/" + uid + "/plans?pageSize=300"
                    + (page.isEmpty() ? "" : "&pageToken=" + URLEncoder.encode(page, "UTF-8")), null, null, t);
            if (r.code != 200) throw new Exception(err(r));
            JSONObject j = new JSONObject(r.body);
            JSONArray docs = j.optJSONArray("documents");
            if (docs != null) for (int i = 0; i < docs.length(); i++) {
                JSONObject d = docs.getJSONObject(i);
                String name = d.optString("name"), js = jsonField(d);
                if (js == null) continue;
                try { plans.put(name.substring(name.lastIndexOf('/') + 1), new JSONObject(js)); } catch (Exception ignored) { }
            }
            page = j.optString("nextPageToken", "");
        } while (!page.isEmpty() && ++guard < 200);
        JSONObject out = new JSONObject().put("plans", plans);
        Resp m = http("GET", FS + DOCS + "users/" + uid + "/meta/state", null, null, t);
        if (m.code == 200) {
            String js = jsonField(new JSONObject(m.body));
            if (js != null) out.put("meta", new JSONObject(js));
        } else if (m.code != 404) throw new Exception(err(m));
        return out;
    }

    /** Save changes: {plans:[{id,updated,json}], del:[id], meta:jsonString|null}. */
    static void push(Context c, JSONObject ch) throws Exception {
        String t = token(c), uid = p(c).getString("uid", "");
        String root = DOCS + "users/" + uid + "/";
        JSONArray writes = new JSONArray();
        JSONArray plans = ch.optJSONArray("plans");
        if (plans != null) for (int i = 0; i < plans.length(); i++) {
            JSONObject pl = plans.getJSONObject(i);
            writes.put(update(root + "plans/" + pl.getString("id"), pl.getString("json"), pl.optLong("updated")));
        }
        JSONArray del = ch.optJSONArray("del");
        if (del != null) for (int i = 0; i < del.length(); i++) writes.put(new JSONObject().put("delete", root + "plans/" + del.getString(i)));
        String meta = ch.optString("meta", "");
        if (!meta.isEmpty() && !"null".equals(meta)) writes.put(update(root + "meta/state", meta, ch.optLong("metaUpdated")));
        for (int start = 0; start < writes.length(); start += 400) {
            JSONArray part = new JSONArray();
            for (int k = start; k < Math.min(writes.length(), start + 400); k++) part.put(writes.get(k));
            Resp r = http("POST", FS + "projects/" + PROJECT + "/databases/(default)/documents:commit",
                    new JSONObject().put("writes", part).toString(), "application/json", t);
            if (r.code != 200) throw new Exception(err(r));
        }
    }

    private static JSONObject update(String name, String json, long updated) throws Exception {
        JSONObject fields = new JSONObject()
                .put("json", new JSONObject().put("stringValue", json))
                .put("updated", new JSONObject().put("integerValue", String.valueOf(updated)));
        return new JSONObject().put("update", new JSONObject().put("name", name).put("fields", fields));
    }
}
