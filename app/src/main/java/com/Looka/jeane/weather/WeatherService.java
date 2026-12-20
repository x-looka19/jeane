package com.Looka.jeane.weather;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Fetches real live weather via Android LocationManager + Open-Meteo HTTPS API
 * (no API key required). Pure Java, zero external libraries, zero lambdas.
 */
public class WeatherService {

    private static final String TAG = "WeatherService";
    private static final long MAX_CACHED_LOCATION_AGE_MS = 30L * 60L * 1000L;
    private static final long LOCATION_TIMEOUT_MS = 10000L;
    private static final int HTTP_TIMEOUT_MS = 10000;

    public interface WeatherCallback {
        void onSuccess(String reportText, AppLanguage replyLanguage);
        void onError(String userMessage);
    }

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor(new DaemonFactory());
    private final AtomicInteger requestCounter = new AtomicInteger(0);

    private volatile CancellationSignal activeSignal;
    private volatile LocationListener activeListener;
    private volatile LocationManager activeLocationManager;
    private volatile Runnable activeTimeoutRunnable;

    private static final class DaemonFactory implements ThreadFactory {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "jeanne-weather");
            t.setDaemon(true);
            return t;
        }
    }

    public static boolean isWeatherCommand(String normalized) {
        if (normalized == null || normalized.trim().isEmpty()) return false;

        boolean hasExplicitWeather = CommandText.containsAny(
                normalized, "الطقس", "طقس", "weather", "forecast", "temperature")
            || CommandText.containsAnyPhrase(
                normalized,
                "درجه الحراره", "حاله الطقس", "احوال الطقس", "طقس اليوم", "جو اليوم",
                "what is the weather", "how is the weather", "weather today", "weather in",
                "天気", "気温", "降水");

        if (hasExplicitWeather) {
            return true;
        }

        // Guard ambiguous single words ("جو"/"مطر"/"rain"/"temp"/"雨") against general questions
        boolean isExplanatoryQuestion = CommandText.containsAnyPhrase(
            normalized,
            "اشرح", "لماذا", "سبب", "كيف يحدث", "ما هو ", "ما هي ", "ماذا يعني",
            "explain ", "why does", "why is", "how does", "what causes", "what is ",
            "とは", "なぜ", "仕組み", "教えて");
        if (isExplanatoryQuestion) {
            return false;
        }

        return CommandText.containsAny(
                normalized, "الجو", "جو", "حراره", "الحراره", "مطر", "تمطر",
                "temp", "raining", "rain")
            || CommandText.containsAnyPhrase(normalized, "雨");
    }

    public static boolean hasLocationPermission(Context context) {
        return context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
            || context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static String extractCityQuery(String rawCommand) {
        if (rawCommand == null) return "";
        String cleaned = rawCommand.trim();

        // Japanese pattern: "<city>の天気"
        int jaIdx = cleaned.indexOf("の天気");
        if (jaIdx > 0) {
            String candidate = cleaned.substring(0, jaIdx).trim();
            candidate = candidate.replace("今日の", "").replace("現在の", "").trim();
            if (!candidate.isEmpty() && !isTimeOrGenericPhrase(candidate)) return candidate;
        }

        // Arabic pattern: "الطقس في <city>" / "الجو في <city>" / "الحرارة في <city>"
        String[] arMarkers = new String[]{" في ", " بمدينة ", " بمدينه ", " بولاية ", " بولايه "};
        for (int i = 0; i < arMarkers.length; i++) {
            int idx = cleaned.indexOf(arMarkers[i]);
            if (idx >= 0) {
                String tail = cleaned.substring(idx + arMarkers[i].length()).trim();
                tail = stripTrailingTimeWords(tail);
                if (!tail.isEmpty() && !isSelfLocationPhrase(tail) && !isTimeOrGenericPhrase(tail)) {
                    return tail;
                }
            }
        }

        // English pattern: "weather in <city>" / "forecast for <city>"
        String lower = cleaned.toLowerCase(Locale.ROOT);
        String[] enMarkers = new String[]{" in ", " for ", " at "};
        for (int i = 0; i < enMarkers.length; i++) {
            int idx = lower.indexOf(enMarkers[i]);
            if (idx >= 0) {
                String tail = cleaned.substring(idx + enMarkers[i].length()).trim();
                tail = stripTrailingTimeWords(tail);
                if (!tail.isEmpty() && !isSelfLocationPhrase(tail) && !isTimeOrGenericPhrase(tail)) {
                    return tail;
                }
            }
        }

        return "";
    }

    private static boolean isTimeOrGenericPhrase(String s) {
        String norm = CommandText.normalize(s).trim().toLowerCase(Locale.ROOT);
        String[] nonCityPhrases = new String[]{
            "night", "tonight", "morning", "the morning", "afternoon", "the afternoon",
            "evening", "the evening", "noon", "midnight", "dawn", "dusk",
            "weekend", "the weekend", "week", "a week", "month", "year",
            "hour", "an hour", "minute", "a minute", "summer", "winter", "spring", "fall", "autumn",
            "الليل", "ليل", "ليلا", "الصباح", "صباحا", "المساء", "مساء", "الظهر", "العصر",
            "الفجر", "الشتاء", "الصيف", "الربيع", "الخريف", "الوقت", "الساعه", "ساعه", "دقيقه",
            "夜", "朝", "昼", "夕方", "今夜", "週末"
        };
        for (int i = 0; i < nonCityPhrases.length; i++) {
            if (norm.equals(nonCityPhrases[i])) {
                return true;
            }
        }
        return false;
    }

    private static String stripTrailingTimeWords(String s) {
        String out = s.replaceAll("[؟?!.,،。]+$", "").trim();
        String[] trailing = new String[]{
            "اليوم", "الان", "الآن", "غدا", "غداً", "حاليا", "حالياً",
            "today", "now", "tomorrow", "right now", "currently"
        };
        for (int i = 0; i < trailing.length; i++) {
            String t = trailing[i];
            if (out.toLowerCase(Locale.ROOT).endsWith(" " + t)) {
                out = out.substring(0, out.length() - t.length() - 1).trim();
            } else if (out.equalsIgnoreCase(t)) {
                return "";
            }
        }
        return out;
    }

    private static boolean isSelfLocationPhrase(String s) {
        String norm = CommandText.normalize(s).trim();
        return norm.equals("موقعي")
            || norm.equals("مكاني")
            || norm.equals("منطقتي")
            || norm.equals("هنا")
            || norm.equals("مدينتي")
            || norm.equals("my location")
            || norm.equals("here")
            || norm.equals("my area")
            || norm.equals("現在地");
    }

    public void cancelActive() {
        requestCounter.incrementAndGet();
        clearPendingLocationRequest();
    }

    private void clearPendingLocationRequest() {
        if (activeTimeoutRunnable != null) {
            mainHandler.removeCallbacks(activeTimeoutRunnable);
            activeTimeoutRunnable = null;
        }
        if (activeSignal != null) {
            try {
                activeSignal.cancel();
            } catch (Exception ignored) {}
            activeSignal = null;
        }
        if (activeListener != null && activeLocationManager != null) {
            try {
                activeLocationManager.removeUpdates(activeListener);
            } catch (Exception ignored) {}
        }
        activeListener = null;
        activeLocationManager = null;
    }

    public void fetchWeatherForCity(
        final String city,
        final AppLanguage language,
        final WeatherCallback callback
    ) {
        cancelActive();
        final int requestId = requestCounter.get();
        final AppLanguage lang = language != null ? language : AppLanguage.ARABIC;

        ioExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String encoded = URLEncoder.encode(city.trim(), "UTF-8");
                    String geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name="
                        + encoded + "&count=1&language=" + lang.getCode() + "&format=json";
                    JSONObject geo = getJson(geoUrl);
                    JSONArray results = geo.optJSONArray("results");
                    if (results == null || results.length() == 0) {
                        if (requestId == requestCounter.get()) {
                            deliverError(requestId, callback, cityNotFoundMessage(city, lang));
                        }
                        return;
                    }
                    JSONObject first = results.getJSONObject(0);
                    double lat = first.getDouble("latitude");
                    double lon = first.getDouble("longitude");
                    String name = first.optString("name", city);
                    String country = first.optString("country", "");
                    String displayCity = country.isEmpty() ? name : (name + "، " + country);
                    if (lang == AppLanguage.ENGLISH) {
                        displayCity = country.isEmpty() ? name : (name + ", " + country);
                    } else if (lang == AppLanguage.JAPANESE) {
                        displayCity = country.isEmpty() ? name : (country + " " + name);
                    }

                    String report = fetchForecastReport(lat, lon, displayCity, lang);
                    if (requestId == requestCounter.get()) {
                        deliverSuccess(requestId, callback, report, lang);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "City weather fetch failed", e);
                    if (requestId == requestCounter.get()) {
                        deliverError(requestId, callback, networkErrorMessage(e, lang));
                    }
                }
            }
        });
    }

    @SuppressLint("MissingPermission")
    public void fetchWeatherForCurrentLocation(
        final Context context,
        final AppLanguage language,
        final WeatherCallback callback
    ) {
        cancelActive();
        final int requestId = requestCounter.get();
        final AppLanguage lang = language != null ? language : AppLanguage.ARABIC;

        if (!hasLocationPermission(context)) {
            deliverError(requestId, callback, noPermissionMessage(lang));
            return;
        }

        final LocationManager lm = (LocationManager) context.getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) {
            deliverError(requestId, callback, noLocationFixMessage(lang));
            return;
        }

        Location recent = findBestLastKnownLocation(lm);
        if (recent != null) {
            fetchByCoordinates(requestId, recent.getLatitude(), recent.getLongitude(), lang, callback);
            return;
        }

        final String provider = pickBestEnabledProvider(lm);
        if (provider == null) {
            deliverError(requestId, callback, locationDisabledMessage(lang));
            return;
        }

        final AtomicBoolean resolved = new AtomicBoolean(false);
        activeLocationManager = lm;

        final Runnable timeoutRunnable = new Runnable() {
            @Override
            public void run() {
                if (requestId != requestCounter.get()) return;
                if (!resolved.compareAndSet(false, true)) return;
                clearPendingLocationRequest();
                deliverError(requestId, callback, noLocationFixMessage(lang));
            }
        };
        activeTimeoutRunnable = timeoutRunnable;
        mainHandler.postDelayed(timeoutRunnable, LOCATION_TIMEOUT_MS);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            CancellationSignal signal = new CancellationSignal();
            activeSignal = signal;
            try {
                lm.getCurrentLocation(provider, signal, mainExecutorCompat(), new Consumer<Location>() {
                    @Override
                    public void accept(Location location) {
                        if (requestId != requestCounter.get()) return;
                        if (!resolved.compareAndSet(false, true)) return;
                        clearPendingLocationRequest();
                        if (location == null) {
                            deliverError(requestId, callback, noLocationFixMessage(lang));
                            return;
                        }
                        fetchByCoordinates(requestId, location.getLatitude(), location.getLongitude(), lang, callback);
                    }
                });
            } catch (Exception e) {
                Log.e(TAG, "getCurrentLocation failed", e);
                if (resolved.compareAndSet(false, true)) {
                    clearPendingLocationRequest();
                    deliverError(requestId, callback, noLocationFixMessage(lang));
                }
            }
        } else {
            LocationListener listener = new LocationListener() {
                @Override
                public void onLocationChanged(Location location) {
                    if (requestId != requestCounter.get()) return;
                    if (!resolved.compareAndSet(false, true)) return;
                    clearPendingLocationRequest();
                    if (location == null) {
                        deliverError(requestId, callback, noLocationFixMessage(lang));
                        return;
                    }
                    fetchByCoordinates(requestId, location.getLatitude(), location.getLongitude(), lang, callback);
                }

                @Override
                public void onStatusChanged(String p, int status, Bundle extras) {}

                @Override
                public void onProviderEnabled(String p) {}

                @Override
                public void onProviderDisabled(String p) {}
            };
            activeListener = listener;
            try {
                lm.requestSingleUpdate(provider, listener, Looper.getMainLooper());
            } catch (Exception e) {
                Log.e(TAG, "requestSingleUpdate failed", e);
                if (resolved.compareAndSet(false, true)) {
                    clearPendingLocationRequest();
                    deliverError(requestId, callback, noLocationFixMessage(lang));
                }
            }
        }
    }

    private java.util.concurrent.Executor mainExecutorCompat() {
        return new java.util.concurrent.Executor() {
            @Override
            public void execute(Runnable command) {
                mainHandler.post(command);
            }
        };
    }

    @SuppressLint("MissingPermission")
    private Location findBestLastKnownLocation(LocationManager lm) {
        List<String> providers = lm.getProviders(true);
        if (providers == null) return null;

        Location best = null;
        long now = System.currentTimeMillis();
        for (int i = 0; i < providers.size(); i++) {
            try {
                Location loc = lm.getLastKnownLocation(providers.get(i));
                if (loc == null) continue;
                if (now - loc.getTime() > MAX_CACHED_LOCATION_AGE_MS) continue;
                if (best == null || loc.getTime() > best.getTime()) {
                    best = loc;
                }
            } catch (SecurityException ignored) {}
        }
        return best;
    }

    private String pickBestEnabledProvider(LocationManager lm) {
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                return LocationManager.NETWORK_PROVIDER;
            }
        } catch (Exception ignored) {}
        try {
            if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                return LocationManager.GPS_PROVIDER;
            }
        } catch (Exception ignored) {}
        try {
            if (lm.isProviderEnabled(LocationManager.PASSIVE_PROVIDER)) {
                return LocationManager.PASSIVE_PROVIDER;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void fetchByCoordinates(
        final int requestId,
        final double lat,
        final double lon,
        final AppLanguage lang,
        final WeatherCallback callback
    ) {
        ioExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String place = reverseGeocodeName(lat, lon, lang);
                    String report = fetchForecastReport(lat, lon, place, lang);
                    if (requestId == requestCounter.get()) {
                        deliverSuccess(requestId, callback, report, lang);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Coordinate weather fetch failed", e);
                    if (requestId == requestCounter.get()) {
                        deliverError(requestId, callback, networkErrorMessage(e, lang));
                    }
                }
            }
        });
    }

    private String reverseGeocodeName(double lat, double lon, AppLanguage lang) {
        String fallback = lang == AppLanguage.ENGLISH
            ? "your location"
            : (lang == AppLanguage.JAPANESE ? "現在地" : "موقعك الحالي");
        try {
            String url = "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude="
                + lat + "&longitude=" + lon + "&localityLanguage=" + lang.getCode();
            JSONObject obj = getJson(url);
            String city = obj.optString("city", "").trim();
            if (city.isEmpty()) {
                city = obj.optString("locality", "").trim();
            }
            if (city.isEmpty()) {
                city = obj.optString("principalSubdivision", "").trim();
            }
            return city.isEmpty() ? fallback : city;
        } catch (Exception ignored) {
            return fallback;
        }
    }

    private String fetchForecastReport(
        double lat,
        double lon,
        String placeName,
        AppLanguage lang
    ) throws Exception {
        String url = "https://api.open-meteo.com/v1/forecast?latitude=" + lat
            + "&longitude=" + lon
            + "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m"
            + "&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1";

        JSONObject root = getJson(url);
        JSONObject current = root.getJSONObject("current");
        double temp = current.getDouble("temperature_2m");
        double feels = current.optDouble("apparent_temperature", temp);
        int humidity = current.optInt("relative_humidity_2m", -1);
        double wind = current.optDouble("wind_speed_10m", -1);
        int code = current.optInt("weather_code", -1);
        String condition = describeWeatherCode(code, lang);

        Double maxTemp = null;
        Double minTemp = null;
        JSONObject daily = root.optJSONObject("daily");
        if (daily != null) {
            JSONArray maxArr = daily.optJSONArray("temperature_2m_max");
            JSONArray minArr = daily.optJSONArray("temperature_2m_min");
            if (maxArr != null && maxArr.length() > 0) maxTemp = maxArr.getDouble(0);
            if (minArr != null && minArr.length() > 0) minTemp = minArr.getDouble(0);
        }

        int t = (int) Math.round(temp);
        int f = (int) Math.round(feels);
        int w = (int) Math.round(wind);

        if (lang == AppLanguage.ENGLISH) {
            StringBuilder sb = new StringBuilder();
            sb.append("Weather in ").append(placeName).append(": ").append(condition)
                .append(", ").append(t).append("°C");
            if (f != t) sb.append(" (feels like ").append(f).append("°C)");
            if (maxTemp != null && minTemp != null) {
                sb.append(". High ").append(Math.round(maxTemp))
                    .append("°, low ").append(Math.round(minTemp)).append("°");
            }
            if (humidity >= 0) sb.append(". Humidity ").append(humidity).append("%");
            if (wind >= 0) sb.append(", wind ").append(w).append(" km/h");
            sb.append(".");
            return sb.toString();
        }

        if (lang == AppLanguage.JAPANESE) {
            StringBuilder sb = new StringBuilder();
            sb.append(placeName).append("の天気は").append(condition)
                .append("、気温は").append(t).append("℃");
            if (maxTemp != null && minTemp != null) {
                sb.append("（最高").append(Math.round(maxTemp))
                    .append("℃、最低").append(Math.round(minTemp)).append("℃）");
            }
            if (humidity >= 0) sb.append("、湿度").append(humidity).append("%");
            if (wind >= 0) sb.append("、風速").append(w).append("km/h");
            sb.append("です。");
            return sb.toString();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("الطقس الآن في ").append(placeName).append(": ").append(condition)
            .append("، درجة الحرارة ").append(t).append("°م");
        if (f != t) sb.append(" (المحسوسة ").append(f).append("°م)");
        if (maxTemp != null && minTemp != null) {
            sb.append(". العظمى ").append(Math.round(maxTemp))
                .append("° والصغرى ").append(Math.round(minTemp)).append("°");
        }
        if (humidity >= 0) sb.append(". الرطوبة ").append(humidity).append("%");
        if (wind >= 0) sb.append(" والرياح ").append(w).append(" كم/س");
        sb.append(".");
        return sb.toString();
    }

    private JSONObject getJson(String urlString) throws Exception {
        HttpURLConnection conn = null;
        BufferedReader reader = null;
        try {
            URL url = new URL(urlString);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(HTTP_TIMEOUT_MS);
            conn.setReadTimeout(HTTP_TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("User-Agent", "JEANNE-Android/1.0");

            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) {
                throw new Exception("HTTP " + code);
            }

            reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return new JSONObject(sb.toString());
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception ignored) {}
            }
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private String describeWeatherCode(int code, AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            if (code == 0) return "clear sky";
            if (code == 1 || code == 2) return "partly cloudy";
            if (code == 3) return "overcast";
            if (code == 45 || code == 48) return "foggy";
            if (code >= 51 && code <= 57) return "drizzle";
            if (code >= 61 && code <= 67) return "rain";
            if (code >= 71 && code <= 77) return "snow";
            if (code >= 80 && code <= 82) return "rain showers";
            if (code == 85 || code == 86) return "snow showers";
            if (code >= 95) return "thunderstorm";
            return "mixed conditions";
        }
        if (lang == AppLanguage.JAPANESE) {
            if (code == 0) return "快晴";
            if (code == 1 || code == 2) return "晴れ時々くもり";
            if (code == 3) return "くもり";
            if (code == 45 || code == 48) return "霧";
            if (code >= 51 && code <= 57) return "霧雨";
            if (code >= 61 && code <= 67) return "雨";
            if (code >= 71 && code <= 77) return "雪";
            if (code >= 80 && code <= 82) return "にわか雨";
            if (code == 85 || code == 86) return "雪のにわか降り";
            if (code >= 95) return "雷雨";
            return "曇りがち";
        }
        if (code == 0) return "صحو ومشمس";
        if (code == 1 || code == 2) return "غائم جزئياً";
        if (code == 3) return "غائم";
        if (code == 45 || code == 48) return "ضبابي";
        if (code >= 51 && code <= 57) return "رذاذ خفيف";
        if (code >= 61 && code <= 67) return "ممطر";
        if (code >= 71 && code <= 77) return "ثلوج";
        if (code >= 80 && code <= 82) return "زخات مطر";
        if (code == 85 || code == 86) return "زخات ثلجية";
        if (code >= 95) return "عاصفة رعدية";
        return "أجواء متقلبة";
    }

    private void deliverSuccess(final int requestId, final WeatherCallback callback, final String text, final AppLanguage lang) {
        if (callback == null) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (requestId != requestCounter.get()) return;
                callback.onSuccess(text, lang);
            }
        });
    }

    private void deliverError(final int requestId, final WeatherCallback callback, final String message) {
        if (callback == null) return;
        mainHandler.post(new Runnable() {
            @Override
            public void run() {
                if (requestId != requestCounter.get()) return;
                callback.onError(message);
            }
        });
    }

    private String cityNotFoundMessage(String city, AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            return "I couldn't find weather data for \"" + city + "\".";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "「" + city + "」の天気情報が見つかりませんでした。";
        }
        return "لم أجد بيانات طقس لمدينة \"" + city + "\".";
    }

    private String networkErrorMessage(Exception e, AppLanguage lang) {
        String detail = e != null && e.getLocalizedMessage() != null ? e.getLocalizedMessage() : "";
        if (lang == AppLanguage.ENGLISH) {
            return "Couldn't fetch weather right now. Check your internet connection."
                + (detail.isEmpty() ? "" : " (" + detail + ")");
        }
        if (lang == AppLanguage.JAPANESE) {
            return "天気を取得できませんでした。インターネット接続を確認してください。";
        }
        return "تعذر جلب حالة الطقس حالياً. تحقّق من اتصال الإنترنت.";
    }

    private String noPermissionMessage(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            return "Please allow location permission, or ask with a city name like \"weather in Paris\".";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "位置情報の許可を与えるか、「東京の天気」のように都市名を教えてください。";
        }
        return "اسمح بصلاحية الموقع لمعرفة طقس مكانك، أو اسأل باسم المدينة مثل: الطقس في الجزائر.";
    }

    private String locationDisabledMessage(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            return "Location services are turned off. Turn them on or ask with a city name.";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "位置情報サービスがオフです。オンにするか都市名を教えてください。";
        }
        return "خدمة الموقع متوقفة على الجهاز. فعّلها أو اسأل باسم المدينة مثل: الطقس في الجزائر.";
    }

    private String noLocationFixMessage(AppLanguage lang) {
        if (lang == AppLanguage.ENGLISH) {
            return "I couldn't determine your current location right now. Try asking with a city name like \"weather in Algiers\".";
        }
        if (lang == AppLanguage.JAPANESE) {
            return "現在地を取得できませんでした。「東京の天気」のように都市名で聞いてみてください。";
        }
        return "تعذر تحديد موقعك الحالي الآن. جرّب أن تذكر اسم المدينة مثل: الطقس في الجزائر.";
    }
}
