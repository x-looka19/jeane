package com.Looka.jeane.skills;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.Settings;
import com.Looka.jeane.core.AppLanguage;
import com.Looka.jeane.core.CommandText;
import com.Looka.jeane.core.IntentLauncher;
import com.Looka.jeane.core.Skill;

/**
 * Quick local device controls: flashlight torch toggle, battery status,
 * internet connectivity status, and system settings panels (Wi-Fi / Bluetooth / DND).
 * Pure Java, zero lambdas.
 */
public class DeviceControlSkill implements Skill {

    private static final int ACTION_NONE = 0;
    private static final int ACTION_TORCH_ON = 1;
    private static final int ACTION_TORCH_OFF = 2;
    private static final int ACTION_BATTERY = 3;
    private static final int ACTION_INTERNET = 4;
    private static final int ACTION_PANEL_WIFI = 5;
    private static final int ACTION_PANEL_BLUETOOTH = 6;
    private static final int ACTION_PANEL_DND = 7;

    private static final String[] TORCH_ON_PHRASES = new String[]{
        "شغل الفلاش", "افتح الفلاش", "شغل المصباح", "افتح المصباح",
        "شغل الكشاف", "افتح الكشاف", "اضئ الفلاش", "نور الفلاش", "فلاش",
        "turn on flashlight", "turn on the flashlight", "flashlight on",
        "turn on torch", "turn on the torch", "torch on", "enable flashlight",
        "open flashlight",
        "ライトをつけて", "ライトオン", "フラッシュをつけて", "懐中電灯をつけて", "懐中電灯オン"
    };

    private static final String[] TORCH_OFF_PHRASES = new String[]{
        "اطفئ الفلاش", "طفي الفلاش", "سكر الفلاش", "اقفل الفلاش", "اغلق الفلاش",
        "اطفئ المصباح", "طفي المصباح", "سكر المصباح", "اقفل المصباح", "اغلق المصباح",
        "اطفئ الكشاف", "طفي الكشاف", "سكر الكشاف", "اقفل الكشاف", "اغلق الكشاف",
        "turn off flashlight", "turn off the flashlight", "flashlight off",
        "turn off torch", "turn off the torch", "torch off", "disable flashlight",
        "close flashlight",
        "ライトを消して", "ライトオフ", "フラッシュを消して", "懐中電灯を消して", "懐中電灯オフ"
    };

    private static final String[] BATTERY_PHRASES = new String[]{
        "كم شحن البطاريه", "كم البطاريه", "شحن البطاريه", "نسبه البطاريه",
        "حاله البطاريه", "مستوي البطاريه", "البطاريه كم", "فحص البطاريه",
        "هل البطاريه تشحن", "battery level", "battery status", "battery percentage",
        "check battery", "how much battery", "my battery", "is it charging",
        "バッテリー残量", "バッテリー状態", "電池残量", "充電残量", "充電状態"
    };

    private static final String[] BATTERY_EXACT = new String[]{
        "البطاريه", "بطاريه", "battery", "バッテリー", "電池"
    };

    private static final String[] INTERNET_PHRASES = new String[]{
        "هل النت متصل", "هل الانترنت متصل", "حاله النت", "حاله الانترنت",
        "فحص الانترنت", "فحص النت", "اتصال الانترنت", "اتصال النت",
        "هل يوجد نت", "هل يوجد انترنت", "هل فيه نت", "هل فيه انترنت",
        "هل هناك انترنت", "هل انا متصل", "حاله الشبكه",
        "check internet", "internet status", "internet connection", "am i online",
        "am i connected", "check connection", "network status", "check wifi",
        "wifi status", "ネット接続", "ネット状態", "インターネット接続",
        "ネットにつながってる", "オンライン確認", "通信状態"
    };

    private static final String[] WIFI_PANEL_PHRASES = new String[]{
        "افتح الواي فاي", "افتح واي فاي", "لوحه الواي فاي", "اعدادات الواي فاي",
        "شاشه الواي فاي", "واي فاي", "الواي فاي",
        "open wifi", "open wi fi", "wifi settings", "wi fi settings",
        "wifi panel", "wi fi panel", "show wifi", "show wifi settings",
        "wifi設定", "wi fi設定", "wifiを開いて", "ワイファイ設定", "ワイファイを開いて"
    };

    private static final String[] BLUETOOTH_PANEL_PHRASES = new String[]{
        "افتح البلوتوث", "افتح بلوتوث", "لوحه البلوتوث", "اعدادات البلوتوث",
        "شاشه البلوتوث", "البلوتوث", "بلوتوث",
        "open bluetooth", "bluetooth settings", "bluetooth panel",
        "show bluetooth", "show bluetooth settings",
        "bluetooth設定", "bluetoothを開いて", "ブルートゥース設定", "ブルートゥースを開いて"
    };

    private static final String[] DND_PANEL_PHRASES = new String[]{
        "افتح عدم الازعاج", "لوحه عدم الازعاج", "اعدادات عدم الازعاج",
        "وضع عدم الازعاج", "اعدادات الصوت", "لوحه الصوت",
        "open do not disturb", "do not disturb settings", "dnd settings",
        "open dnd", "sound settings", "open sound settings", "volume panel",
        "おやすみモード", "おやすみモード設定", "音量設定", "サウンド設定", "サイレント設定"
    };

    private static final String[] EXPLANATORY_STARTS = new String[]{
        "ما هو ", "ما هي ", "ماهو ", "ماهي ", "لماذا ", "اشرح ", "عرف ", "كيف يعمل ", "كيف تعمل ",
        "what is ", "why is ", "why does ", "explain ", "how does ", "tell me about "
    };

    @Override
    public boolean canHandle(String normalizedCommand) {
        return detectAction(normalizedCommand) != ACTION_NONE;
    }

    /**
     * Flashlight, battery status, and internet status are safe while locked.
     * Opening Wi-Fi, Bluetooth, or DND system panels requires unlocking first.
     */
    public boolean isSensitiveCommand(String normalizedCommand) {
        int action = detectAction(normalizedCommand);
        return action == ACTION_PANEL_WIFI
            || action == ACTION_PANEL_BLUETOOTH
            || action == ACTION_PANEL_DND;
    }

    @Override
    public String execute(Context context, String rawCommand, String normalizedCommand, AppLanguage language) {
        int action = detectAction(normalizedCommand);
        switch (action) {
            case ACTION_TORCH_ON:
                return setFlashlight(context, true, language);
            case ACTION_TORCH_OFF:
                return setFlashlight(context, false, language);
            case ACTION_BATTERY:
                return readBatteryStatus(context, language);
            case ACTION_INTERNET:
                return readInternetStatus(context, language);
            case ACTION_PANEL_WIFI:
                return openWifiPanel(context, language);
            case ACTION_PANEL_BLUETOOTH:
                return openBluetoothPanel(context, language);
            case ACTION_PANEL_DND:
                return openDndOrSoundPanel(context, language);
            default:
                return "";
        }
    }

    private int detectAction(String normalizedCommand) {
        if (normalizedCommand == null) return ACTION_NONE;
        String trimmed = normalizedCommand.trim();
        if (trimmed.isEmpty()) return ACTION_NONE;

        if (startsWithExplanatory(trimmed)) {
            return ACTION_NONE;
        }
        if (trimmed.split("\\s+").length > 7) {
            return ACTION_NONE;
        }

        // Check flashlight off before on to avoid "فلاش" matching "أطفئ الفلاش"
        if (matchesPhraseStrict(normalizedCommand, trimmed, TORCH_OFF_PHRASES)) {
            return ACTION_TORCH_OFF;
        }
        if (matchesTorchOn(normalizedCommand, trimmed)) {
            return ACTION_TORCH_ON;
        }

        if (isExactAny(trimmed, BATTERY_EXACT)
                || CommandText.containsAnyPhrase(normalizedCommand, BATTERY_PHRASES)) {
            return ACTION_BATTERY;
        }

        if (CommandText.containsAnyPhrase(normalizedCommand, INTERNET_PHRASES)) {
            return ACTION_INTERNET;
        }

        if (matchesPanel(normalizedCommand, trimmed, WIFI_PANEL_PHRASES)) {
            return ACTION_PANEL_WIFI;
        }
        if (matchesPanel(normalizedCommand, trimmed, BLUETOOTH_PANEL_PHRASES)) {
            return ACTION_PANEL_BLUETOOTH;
        }
        if (matchesPanel(normalizedCommand, trimmed, DND_PANEL_PHRASES)) {
            return ACTION_PANEL_DND;
        }

        return ACTION_NONE;
    }

    private boolean startsWithExplanatory(String trimmed) {
        for (int i = 0; i < EXPLANATORY_STARTS.length; i++) {
            String p = CommandText.normalize(EXPLANATORY_STARTS[i]).trim() + " ";
            if (trimmed.startsWith(p)) {
                return true;
            }
        }
        return trimmed.contains("とは") || trimmed.contains("を説明");
    }

    private boolean matchesTorchOn(String normalizedCommand, String trimmed) {
        if (trimmed.equals("فلاش") || trimmed.equals("الفلاش")
                || trimmed.equals("مصباح") || trimmed.equals("المصباح")
                || trimmed.equals("الكشاف") || trimmed.equals("flashlight")
                || trimmed.equals("torch")) {
            return true;
        }
        for (int i = 0; i < TORCH_ON_PHRASES.length; i++) {
            String p = CommandText.normalize(TORCH_ON_PHRASES[i]).trim();
            if (p.equals("فلاش")) continue;
            if (!p.isEmpty() && normalizedCommand.contains(p)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesPhraseStrict(String normalizedCommand, String trimmed, String[] phrases) {
        return CommandText.containsAnyPhrase(normalizedCommand, phrases)
            || isExactAny(trimmed, phrases);
    }

    private boolean matchesPanel(String normalizedCommand, String trimmed, String[] phrases) {
        if (trimmed.split("\\s+").length > 5) {
            return false;
        }
        for (int i = 0; i < phrases.length; i++) {
            String p = CommandText.normalize(phrases[i]).trim();
            if (trimmed.equals(p)) {
                return true;
            }
            if (p.contains(" ") && normalizedCommand.contains(" " + p + " ")) {
                return true;
            }
            if (containsJapanese(p) && normalizedCommand.contains(p)) {
                return true;
            }
        }
        return false;
    }

    private boolean isExactAny(String trimmed, String[] values) {
        for (int i = 0; i < values.length; i++) {
            if (trimmed.equals(CommandText.normalize(values[i]).trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean containsJapanese(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= '\u3040' && c <= '\u30FF') || (c >= '\u4E00' && c <= '\u9FFF')) {
                return true;
            }
        }
        return false;
    }

    private String setFlashlight(Context context, boolean enable, AppLanguage language) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return text(language,
                "ميزة التحكم بالمصباح تتطلب Android 6 أو أحدث.",
                "Flashlight control requires Android 6 or newer.",
                "ライトの切り替えはAndroid 6以降に対応しています。");
        }
        try {
            CameraManager cm = (CameraManager) context.getSystemService(Context.CAMERA_SERVICE);
            if (cm == null) {
                return text(language,
                    "لا يمكن الوصول إلى فلاش الكاميرا على هذا الجهاز.",
                    "Camera flashlight is not available on this device.",
                    "この端末ではカメラライトにアクセスできません。");
            }
            String torchId = findTorchCameraId(cm);
            if (torchId == null) {
                return text(language,
                    "هذا الجهاز لا يحتوي على مصباح فلاش متاح.",
                    "No flashlight is available on this device.",
                    "この端末には利用可能なライトがありません。");
            }
            cm.setTorchMode(torchId, enable);
            if (enable) {
                return text(language,
                    "تم تشغيل المصباح اليدوي.",
                    "Flashlight turned on.",
                    "ライトをつけました。");
            }
            return text(language,
                "تم إطفاء المصباح اليدوي.",
                "Flashlight turned off.",
                "ライトを消しました。");
        } catch (Exception e) {
            return text(language,
                "تعذر تغيير حالة المصباح حالياً. تأكد أن الكاميرا غير مستخدمة.",
                "Couldn't toggle the flashlight right now. Make sure the camera isn't in use.",
                "現在ライトを切り替えられません。カメラが使用中でないか確認してください。");
        }
    }

    private String findTorchCameraId(CameraManager cm) throws Exception {
        String[] ids = cm.getCameraIdList();
        if (ids == null) return null;
        String fallbackId = null;
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            CameraCharacteristics chars = cm.getCameraCharacteristics(id);
            Boolean hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
            if (hasFlash == null || !hasFlash.booleanValue()) continue;
            Integer facing = chars.get(CameraCharacteristics.LENS_FACING);
            if (facing != null && facing.intValue() == CameraCharacteristics.LENS_FACING_BACK) {
                return id;
            }
            if (fallbackId == null) {
                fallbackId = id;
            }
        }
        return fallbackId;
    }

    public static String readBatteryStatusSummary(Context context, AppLanguage language) {
        Intent batteryIntent = null;
        try {
            IntentFilter filter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            batteryIntent = context.registerReceiver(null, filter);
        } catch (RuntimeException ignored) {}

        if (batteryIntent == null) {
            return staticText(language,
                "تعذر قراءة حالة البطارية حالياً.",
                "Couldn't read battery status right now.",
                "現在バッテリー状態を取得できません。");
        }

        int level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
        int status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = batteryIntent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);

        int percent = (level >= 0 && scale > 0) ? (int) Math.round((level * 100.0) / scale) : -1;
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
            || status == BatteryManager.BATTERY_STATUS_FULL
            || plugged != 0;
        boolean full = status == BatteryManager.BATTERY_STATUS_FULL;

        if (percent < 0) {
            return staticText(language,
                "تعذر تحديد نسبة البطارية.",
                "Couldn't determine the battery percentage.",
                "バッテリー残量を特定できませんでした。");
        }

        if (language == AppLanguage.ENGLISH) {
            if (full) return "Battery is at " + percent + "% and fully charged.";
            return "Battery is at " + percent + "% and " + (charging ? "charging now." : "not charging.");
        }
        if (language == AppLanguage.JAPANESE) {
            if (full) return "バッテリー残量は" + percent + "%で、満充電です。";
            return "バッテリー残量は" + percent + "%です。" + (charging ? "現在充電中です。" : "充電していません。");
        }
        if (full) return "نسبة البطارية " + percent + "% وهي مشحونة بالكامل.";
        return "نسبة البطارية " + percent + "%، " + (charging ? "وتشحن الآن." : "ولا تشحن حالياً.");
    }

    private String readBatteryStatus(Context context, AppLanguage language) {
        return readBatteryStatusSummary(context, language);
    }

    @SuppressWarnings("deprecation")
    public static int getInternetConnectionType(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return -1;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Network network = cm.getActiveNetwork();
                if (network == null) return 0;
                NetworkCapabilities caps = cm.getNetworkCapabilities(network);
                if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return 0;
                }
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return 1;
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return 2;
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return 3;
                return 4;
            } else {
                NetworkInfo info = cm.getActiveNetworkInfo();
                if (info == null || !info.isConnected()) return 0;
                int netType = info.getType();
                if (netType == ConnectivityManager.TYPE_WIFI) return 1;
                if (netType == ConnectivityManager.TYPE_MOBILE) return 2;
                if (netType == ConnectivityManager.TYPE_ETHERNET) return 3;
                return 4;
            }
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static boolean isInternetConnected(Context context) {
        return getInternetConnectionType(context) > 0;
    }

    public static String readInternetStatusSummary(Context context, AppLanguage language) {
        int type = getInternetConnectionType(context);
        if (type < 0) {
            return staticText(language,
                "تعذر التحقق من حالة الاتصال بالإنترنت.",
                "Couldn't check internet status.",
                "インターネット接続状態を確認できません。");
        }
        if (type == 0) {
            return staticText(language,
                "غير متصل بالإنترنت حالياً.",
                "You are currently offline.",
                "現在インターネットに接続されていません。");
        }
        if (type == 1) {
            return staticText(language,
                "متصل بالإنترنت عبر شبكة Wi-Fi.",
                "Connected to the internet via Wi-Fi.",
                "Wi-Fi経由でインターネットに接続しています。");
        }
        if (type == 2) {
            return staticText(language,
                "متصل بالإنترنت عبر بيانات الهاتف.",
                "Connected to the internet via mobile data.",
                "モバイルデータ通信でインターネットに接続しています。");
        }
        if (type == 3) {
            return staticText(language,
                "متصل بالإنترنت عبر كابل Ethernet.",
                "Connected to the internet via Ethernet.",
                "Ethernetでインターネットに接続しています。");
        }
        return staticText(language,
            "متصل بالإنترنت.",
            "Connected to the internet.",
            "インターネットに接続しています。");
    }

    private String readInternetStatus(Context context, AppLanguage language) {
        return readInternetStatusSummary(context, language);
    }

    private static String staticText(AppLanguage language, String ar, String en, String ja) {
        if (language == AppLanguage.ENGLISH) return en;
        if (language == AppLanguage.JAPANESE) return ja;
        return ar;
    }

    private String openWifiPanel(Context context, AppLanguage language) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (IntentLauncher.launch(context, new Intent(Settings.Panel.ACTION_WIFI))) {
                return text(language,
                    "فتحت لوحة الواي فاي.",
                    "Opening the Wi-Fi panel.",
                    "Wi-Fiパネルを開きました。");
            }
        }
        if (IntentLauncher.launch(context, new Intent(Settings.ACTION_WIFI_SETTINGS))) {
            return text(language,
                "فتحت إعدادات الواي فاي.",
                "Opening Wi-Fi settings.",
                "Wi-Fi設定を開きました。");
        }
        return text(language,
            "تعذر فتح إعدادات الواي فاي.",
            "Couldn't open Wi-Fi settings.",
            "Wi-Fi設定を開けませんでした。");
    }

    private String openBluetoothPanel(Context context, AppLanguage language) {
        if (IntentLauncher.launch(context, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) {
            return text(language,
                "فتحت إعدادات البلوتوث.",
                "Opening Bluetooth settings.",
                "Bluetooth設定を開きました。");
        }
        return text(language,
            "تعذر فتح إعدادات البلوتوث.",
            "Couldn't open Bluetooth settings.",
            "Bluetooth設定を開けませんでした。");
    }

    private String openDndOrSoundPanel(Context context, AppLanguage language) {
        if (IntentLauncher.launch(context, new Intent(Settings.ACTION_SOUND_SETTINGS))) {
            return text(language,
                "فتحت إعدادات الصوت وعدم الإزعاج.",
                "Opening Sound & Do Not Disturb settings.",
                "サウンド・おやすみモード設定を開きました。");
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (IntentLauncher.launch(context, new Intent(Settings.Panel.ACTION_VOLUME))) {
                return text(language,
                    "فتحت لوحة الصوت.",
                    "Opening the volume panel.",
                    "音量パネルを開きました。");
            }
        }
        return text(language,
            "تعذر فتح إعدادات الصوت وعدم الإزعاج.",
            "Couldn't open Sound & Do Not Disturb settings.",
            "サウンド・おやすみモード設定を開けませんでした。");
    }

    private String text(AppLanguage language, String ar, String en, String ja) {
        if (language == AppLanguage.ENGLISH) return en;
        if (language == AppLanguage.JAPANESE) return ja;
        return ar;
    }
}
