package com.moto.resolutionmaster;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class LocalizationHelper {

    private static final String PREFS = "ui_localization";
    private static final String KEY_LANGUAGE = "language";
    private static final String EN = "en";
    private static final String RU = "ru";

    private static boolean sInitialized;
    private static boolean sEnglish;
    private static boolean sTranslationsLoaded;
    private static final Map<String, String> TRANSLATIONS = new HashMap<>();
    private static final List<Map.Entry<String, String>> PHRASES = new ArrayList<>();
    private static final Map<String, String> SHORT_WORDS = new HashMap<>();

    static {
        SHORT_WORDS.put("Вкл", "On");
        SHORT_WORDS.put("Выкл", "Off");
        SHORT_WORDS.put("Сток", "Stock");
        SHORT_WORDS.put("Да", "Yes");
        SHORT_WORDS.put("Нет", "No");
        SHORT_WORDS.put("Тач", "Touch");
        SHORT_WORDS.put("Готово", "Done");
        SHORT_WORDS.put("Гц", "Hz");
        SHORT_WORDS.put("мс", "ms");
        SHORT_WORDS.put("КБ", "KB");
        SHORT_WORDS.put("МБ", "MB");
        SHORT_WORDS.put("ГБ", "GB");
        SHORT_WORDS.put("мА", "mA");
        SHORT_WORDS.put("мВ", "mV");
        SHORT_WORDS.put("мАч", "mAh");
        SHORT_WORDS.put("Клон", "Clone");
    }

    private LocalizationHelper() {}

    public static synchronized void initialize(Context context) {
        if (context == null) return;
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String language = prefs.getString(KEY_LANGUAGE, "system");
        sEnglish = EN.equals(language)
            || ("system".equals(language) && !RU.equals(Locale.getDefault().getLanguage()));
        sInitialized = true;
        if (sEnglish) loadTranslations(context);
    }

    public static Context wrap(Context context) {
        if (context == null) return null;
        initialize(context);
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String selected = prefs.getString(KEY_LANGUAGE, "system");
        Locale locale = "system".equals(selected)
            ? Locale.getDefault() : new Locale(selected);
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        if (Build.VERSION.SDK_INT >= 24) {
            configuration.setLocale(locale);
        } else {
            configuration.locale = locale;
        }
        return context.createConfigurationContext(configuration);
    }

    public static synchronized void toggleLanguage(Context context) {
        initialize(context);
        sEnglish = !sEnglish;
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_LANGUAGE, sEnglish ? EN : RU).apply();
        if (sEnglish) loadTranslations(context);
        Locale locale = new Locale(sEnglish ? EN : RU);
        Locale.setDefault(locale);
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        if (Build.VERSION.SDK_INT >= 24) {
            configuration.setLocale(locale);
        } else {
            configuration.locale = locale;
        }
        context.getApplicationContext().getResources().updateConfiguration(
            configuration, context.getResources().getDisplayMetrics());
    }

    public static boolean isEnglish(Context context) {
        initialize(context);
        return sEnglish;
    }

    public static String getToggleLabel(Context context) {
        return isEnglish(context) ? "RU" : "EN";
    }

    public static String t(String text) {
        if (!sInitialized || !sEnglish || text == null || text.isEmpty()) return text;
        String exact = TRANSLATIONS.get(text);
        if (exact != null) return exact;
        String result = text;
        for (Map.Entry<String, String> entry : PHRASES) {
            if (result.contains(entry.getKey())) {
                result = result.replace(entry.getKey(), entry.getValue());
            }
        }
        for (Map.Entry<String, String> entry : SHORT_WORDS.entrySet()) {
            result = result.replaceAll(
                "(?<![А-Яа-яЁё])" + Pattern.quote(entry.getKey()) + "(?![А-Яа-яЁё])",
                entry.getValue());
        }
        return result;
    }

    public static CharSequence t(CharSequence text) {
        return text == null ? null : t(text.toString());
    }

    public static Toast toast(Context context, CharSequence text, int duration) {
        initialize(context);
        return Toast.makeText(context, t(text), duration);
    }

    public static AlertDialog.Builder dialogBuilder(final Context context) {
        initialize(context);
        return new AlertDialog.Builder(context) {
            @Override
            public AlertDialog.Builder setTitle(CharSequence title) {
                super.setTitle(t(title));
                return this;
            }

            @Override
            public AlertDialog.Builder setMessage(CharSequence message) {
                super.setMessage(t(message));
                return this;
            }

            @Override
            public AlertDialog.Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener listener) {
                super.setPositiveButton(t(text), listener);
                return this;
            }

            @Override
            public AlertDialog.Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener listener) {
                super.setNegativeButton(t(text), listener);
                return this;
            }

            @Override
            public AlertDialog.Builder setNeutralButton(CharSequence text, DialogInterface.OnClickListener listener) {
                super.setNeutralButton(t(text), listener);
                return this;
            }

            @Override
            public AlertDialog.Builder setItems(CharSequence[] items, DialogInterface.OnClickListener listener) {
                super.setItems(translateArray(items), listener);
                return this;
            }

            @Override
            public AlertDialog.Builder setSingleChoiceItems(CharSequence[] items, int checkedItem,
                                                              DialogInterface.OnClickListener listener) {
                super.setSingleChoiceItems(translateArray(items), checkedItem, listener);
                return this;
            }

            @Override
            public AlertDialog.Builder setMultiChoiceItems(CharSequence[] items, boolean[] checkedItems,
                                                            DialogInterface.OnMultiChoiceClickListener listener) {
                super.setMultiChoiceItems(translateArray(items), checkedItems, listener);
                return this;
            }

            @Override
            public AlertDialog create() {
                final AlertDialog dialog = super.create();
                dialog.setOnShowListener(new DialogInterface.OnShowListener() {
                    @Override
                    public void onShow(DialogInterface ignored) {
                        localizeDialog(dialog);
                    }
                });
                return dialog;
            }

            @Override
            public AlertDialog show() {
                AlertDialog dialog = super.show();
                localizeDialog(dialog);
                return dialog;
            }
        };
    }

    public static void localizeViewTree(View view) {
        if (!sInitialized || !sEnglish || view == null) return;
        if (view instanceof TextView) {
            TextView textView = (TextView) view;
            CharSequence original = textView.getText();
            String translated = t(original == null ? "" : original.toString());
            if (original != null && !translated.equals(original.toString())) {
                textView.setText(translated);
            }
            if (textView instanceof EditText) {
                EditText editText = (EditText) textView;
                CharSequence hint = editText.getHint();
                String translatedHint = t(hint == null ? "" : hint.toString());
                if (hint != null && !translatedHint.equals(hint.toString())) {
                    editText.setHint(translatedHint);
                }
            }
        }
        CharSequence description = view.getContentDescription();
        if (description != null) {
            String translated = t(description.toString());
            if (!translated.equals(description.toString())) view.setContentDescription(translated);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                localizeViewTree(group.getChildAt(i));
            }
        }
    }

    private static void localizeDialog(final AlertDialog dialog) {
        if (dialog == null || dialog.getWindow() == null) return;
        dialog.getWindow().getDecorView().post(new Runnable() {
            @Override
            public void run() {
                localizeViewTree(dialog.getWindow().getDecorView());
            }
        });
    }

    private static CharSequence[] translateArray(CharSequence[] items) {
        if (items == null) return null;
        CharSequence[] translated = new CharSequence[items.length];
        for (int i = 0; i < items.length; i++) translated[i] = t(items[i]);
        return translated;
    }

    private static synchronized void loadTranslations(Context context) {
        if (sTranslationsLoaded) return;
        try (InputStreamReader reader = new InputStreamReader(
            context.getAssets().open("en_translations.json"), StandardCharsets.UTF_8)) {
            StringBuilder json = new StringBuilder();
            char[] buffer = new char[8192];
            int count;
            while ((count = reader.read(buffer)) != -1) json.append(buffer, 0, count);
            JSONObject object = new JSONObject(json.toString());
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                TRANSLATIONS.put(key, object.getString(key));
            }
            for (Map.Entry<String, String> entry : TRANSLATIONS.entrySet()) {
                String key = entry.getKey();
                if (key.length() >= 4 || (key.length() >= 3 && !key.trim().equals(key))) {
                    PHRASES.add(entry);
                }
            }
            Collections.sort(PHRASES, new Comparator<Map.Entry<String, String>>() {
                @Override
                public int compare(Map.Entry<String, String> left, Map.Entry<String, String> right) {
                    return Integer.compare(right.getKey().length(), left.getKey().length());
                }
            });
            sTranslationsLoaded = true;
        } catch (Throwable ignored) {}
    }
}
