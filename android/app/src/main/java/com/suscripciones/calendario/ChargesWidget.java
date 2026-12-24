package com.suscripciones.calendario;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.Bundle;
import android.util.AtomicFile;
import android.util.Base64;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Widget de próximos cobros. Lee lo último que guardó la app y cuenta los días por su cuenta, así que no hace falta abrirla. */
public class ChargesWidget extends AppWidgetProvider {

    static final String SUB = "widget.sub", DAY = "widget.day";
    private static final String NEW_DAY = "com.suscripciones.calendario.NEW_DAY";
    private static final Locale ES = new Locale("es", "ES");
    private static final int MOST = 8;

    static void save(Context context, String data) throws IOException {
        AtomicFile file = file(context);
        FileOutputStream out = file.startWrite();
        try {
            out.write(data.getBytes(StandardCharsets.UTF_8));
            file.finishWrite(out);
        } catch (IOException e) {
            file.failWrite(out);
            throw e;
        }
    }

    static void refresh(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(new ComponentName(context, ChargesWidget.class));
        if (ids.length == 0) return;
        JSONObject data = read(context);
        for (int id : ids) manager.updateAppWidget(id, draw(context, data, manager.getAppWidgetOptions(id)));
        // a medianoche «Mañana» pasa a ser «Hoy»; sin despertar el móvil
        long midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        context.getSystemService(AlarmManager.class).setWindow(AlarmManager.RTC, midnight + 1000, 10 * 60_000, newDay(context));
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        refresh(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        refresh(context);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (NEW_DAY.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) refresh(context);
    }

    @Override
    public void onDisabled(Context context) {
        context.getSystemService(AlarmManager.class).cancel(newDay(context));
    }

    private static PendingIntent newDay(Context context) {
        return PendingIntent.getBroadcast(context, 0, new Intent(context, ChargesWidget.class).setAction(NEW_DAY), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), "widget.json"));
    }

    private static JSONObject read(Context context) {
        try {
            return new JSONObject(new String(file(context).readFully(), StandardCharsets.UTF_8));
        } catch (IOException | JSONException e) {
            return null; // la app aún no se ha abierto con esta versión
        }
    }

    private static RemoteViews draw(Context context, JSONObject data, Bundle options) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ArrayList<SizeF> sizes = options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
            if (sizes != null && !sizes.isEmpty()) {
                Map<SizeF, RemoteViews> views = new HashMap<>();
                for (SizeF size : sizes) views.put(size, draw(context, data, size.getWidth(), size.getHeight()));
                return new RemoteViews(views);
            }
        }
        // en vertical, Android da el ancho mínimo y el alto máximo
        return draw(context, data, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180));
    }

    private static RemoteViews draw(Context context, JSONObject data, float width, float height) {
        RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget);
        view.setOnClickPendingIntent(android.R.id.background, open(context, null, null));
        view.removeAllViews(R.id.widget_rows);

        LocalDate today = LocalDate.now();
        String now = today.toString(), month = now.substring(0, 7);
        List<JSONObject> shown = new ArrayList<>();
        long left = 0;
        JSONArray items = data == null ? new JSONArray() : data.optJSONArray("items");
        for (int i = 0; items != null && i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            String day = item.optString("day");
            boolean thisMonth = day.startsWith(month), pending = day.compareTo(now) >= 0 || ("failed".equals(item.optString("kind")) && thisMonth);
            if (!pending) continue;
            if (thisMonth) left += item.optLong("cents");
            shown.add(item);
        }

        NumberFormat euro = NumberFormat.getCurrencyInstance(ES);
        euro.setCurrency(Currency.getInstance("EUR"));
        view.setTextViewText(R.id.widget_total, euro.format(left / 100.0));

        float scale = Math.max(1, context.getResources().getConfiguration().fontScale);
        int room = (int) Math.max(1, Math.min(MOST, (height - 38 - 48 * scale) / Math.max(46, 36 * scale)));
        // en estrecho no caben los dos: la fecha importa más que el precio
        boolean narrow = width < 210;
        view.setTextViewText(R.id.widget_label, narrow ? "Por pagar este mes" : context.getString(R.string.widget_left));
        JSONObject icons = data == null ? null : data.optJSONObject("icons");
        for (JSONObject item : shown.subList(0, Math.min(room, shown.size()))) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_row);
            String sub = item.optString("sub"), day = item.optString("day"), kind = item.optString("kind"), when = when(LocalDate.parse(day), today);
            String price = "ends".equals(kind) ? "" : euro.format(item.optLong("cents") / 100.0);
            String text = "ends".equals(kind) ? "Caduca " + lower(when) : "trial".equals(kind) ? "Fin de prueba " + lower(when) : "failed".equals(kind) ? "Falló · " + when : when;
            row.setTextViewText(R.id.widget_title, item.optString("name"));
            row.setTextViewText(R.id.widget_when, text);
            row.setTextViewText(R.id.widget_price, price);
            row.setViewVisibility(R.id.widget_price, narrow || price.isEmpty() ? View.GONE : View.VISIBLE);
            Bitmap icon = icon(icons == null ? "" : icons.optString(sub));
            if (icon != null) row.setImageViewBitmap(R.id.widget_icon, icon);
            row.setOnClickPendingIntent(R.id.widget_row, open(context, sub, day));
            view.addView(R.id.widget_rows, row);
        }

        view.setViewVisibility(R.id.widget_empty, shown.isEmpty() ? View.VISIBLE : View.GONE);
        view.setTextViewText(R.id.widget_empty, data == null ? "Abre la app para ver aquí tus cobros." : data.optInt("count") == 0 ? "Añade tu primera suscripción." : "No hay más cobros a la vista.");
        return view;
    }

    private static String when(LocalDate day, LocalDate today) {
        if (day.equals(today)) return "Hoy";
        if (day.equals(today.plusDays(1))) return "Mañana";
        return day.format(DateTimeFormatter.ofPattern(day.getYear() == today.getYear() ? "d MMM" : "d MMM yyyy", ES)).replace(".", "");
    }

    private static String lower(String text) {
        return text.substring(0, 1).toLowerCase(ES) + text.substring(1);
    }

    private static Bitmap icon(String png) {
        byte[] bytes = Base64.decode(png, Base64.DEFAULT);
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
    }

    /** Abre la app, en la ficha de ese cobro si se indica. La acción distingue un toque de otro. */
    private static PendingIntent open(Context context, String sub, String day) {
        Intent intent = new Intent(context, MainActivity.class).setAction("widget:" + sub + "|" + day).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (sub != null) intent.putExtra(SUB, sub).putExtra(DAY, day);
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
