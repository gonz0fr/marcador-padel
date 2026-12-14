package com.concept43.padel;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity implements Score.Listener {

    private static final int BG = Color.parseColor("#0E1116");
    private static final int CARD = Color.parseColor("#181D25");
    private static final int GREEN = Color.parseColor("#3DDC97");
    private static final int ORANGE = Color.parseColor("#FF7A59");
    private static final int MUTED = Color.parseColor("#8B96A5");

    private final TextView[] tvSets = new TextView[2];
    private final TextView[] tvGames = new TextView[2];
    private final TextView[] tvPts = new TextView[2];
    private TextView tvMsg;
    private CheckBox cbGold, cbSup;
    private Button bFmt;
    private boolean updating;

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private Button button(String s, int bg, int fg, int sp, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(sp);
        b.setTextColor(fg);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(dp(14));
        b.setBackground(g);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD);
        g.setCornerRadius(dp(18));
        c.setBackground(g);
        c.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        return c;
    }

    private LinearLayout teamRow(String name, int color, int idx) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(8), 0, dp(8));
        TextView n = text(name, 18, color, true);
        n.setGravity(Gravity.START);
        r.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        tvSets[idx] = text("0", 20, MUTED, false);
        tvGames[idx] = text("0", 20, MUTED, false);
        tvPts[idx] = text("0", 44, color, true);
        r.addView(tvSets[idx], new LinearLayout.LayoutParams(dp(56), -2));
        r.addView(tvGames[idx], new LinearLayout.LayoutParams(dp(56), -2));
        r.addView(tvPts[idx], new LinearLayout.LayoutParams(dp(90), -2));
        return r;
    }

    private LinearLayout headerRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        String[] h = {"SETS", "JUEGOS", "PUNTO"};
        int[] w = {56, 56, 90};
        for (int i = 0; i < 3; i++) {
            r.addView(text(h[i], 12, MUTED, false), new LinearLayout.LayoutParams(dp(w[i]), -2));
        }
        return r;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Score.I.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(12), dp(36), dp(12), dp(20));
        sv.addView(root);

        LinearLayout board = card();
        board.addView(headerRow());
        board.addView(teamRow("Nosotros", GREEN, 0));
        board.addView(teamRow("Ellos", ORANGE, 1));
        tvMsg = text("", 14, MUTED, false);
        board.addView(tvMsg);
        root.addView(board);

        LinearLayout pair = new LinearLayout(this);
        pair.setOrientation(LinearLayout.HORIZONTAL);
        Button a = button("+1 Nosotros", GREEN, Color.parseColor("#06281A"), 22, v -> Score.I.point(0));
        Button o = button("+1 Ellos", ORANGE, Color.parseColor("#2C0E05"), 22, v -> Score.I.point(1));
        LinearLayout.LayoutParams lpa = new LinearLayout.LayoutParams(0, dp(110), 1f);
        lpa.rightMargin = dp(5);
        LinearLayout.LayoutParams lpo = new LinearLayout.LayoutParams(0, dp(110), 1f);
        lpo.leftMargin = dp(5);
        pair.addView(a, lpa);
        pair.addView(o, lpo);
        LinearLayout.LayoutParams lpp = new LinearLayout.LayoutParams(-1, -2);
        lpp.bottomMargin = dp(10);
        root.addView(pair, lpp);

        LinearLayout.LayoutParams lpu = new LinearLayout.LayoutParams(-1, dp(56));
        lpu.bottomMargin = dp(12);
        root.addView(button("↶ Deshacer último punto", CARD, Color.WHITE, 17, v -> Score.I.undo()), lpu);

        LinearLayout opts = card();
        cbGold = new CheckBox(this);
        cbGold.setText("Punto de oro en 40-40");
        cbGold.setTextColor(Color.WHITE);
        cbSup = new CheckBox(this);
        cbSup.setText("3.er set: súper tie-break a 10");
        cbSup.setTextColor(Color.WHITE);
        bFmt = button("", BG, Color.WHITE, 15, v -> {
            Score.I.setOptions(Score.I.gold, Score.I.sup, Score.I.fmt == 3 ? 1 : 3);
        });
        cbGold.setOnCheckedChangeListener((cb, on) -> {
            if (!updating) Score.I.setOptions(on, Score.I.sup, Score.I.fmt);
        });
        cbSup.setOnCheckedChangeListener((cb, on) -> {
            if (!updating) Score.I.setOptions(Score.I.gold, on, Score.I.fmt);
        });
        opts.addView(cbGold);
        opts.addView(cbSup);
        opts.addView(bFmt);
        root.addView(opts);

        root.addView(button("Nuevo partido", Color.TRANSPARENT, MUTED, 15, v ->
                new AlertDialog.Builder(this)
                        .setMessage("¿Borrar el partido actual?")
                        .setPositiveButton("Sí, borrar", (d, w) -> Score.I.newMatch())
                        .setNegativeButton("No", null)
                        .show()), new LinearLayout.LayoutParams(-1, dp(52)));

        root.addView(button("Cerrar y parar el mando del reloj", Color.TRANSPARENT, MUTED, 14, v -> {
            stopService(new Intent(this, ScoreService.class));
            finish();
        }), new LinearLayout.LayoutParams(-1, dp(52)));

        TextView help = text("Reloj (pantalla de música):\n⏭ Siguiente = punto nuestro · ⏮ Anterior = punto de ellos\n⏯ Play/Pausa = deshacer", 13, MUTED, false);
        help.setPadding(0, dp(12), 0, 0);
        root.addView(help);

        setContentView(sv);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        startForegroundService(new Intent(this, ScoreService.class));
    }

    @Override
    protected void onStart() {
        super.onStart();
        Score.I.addListener(this);
        onChange();
    }

    @Override
    protected void onStop() {
        Score.I.removeListener(this);
        super.onStop();
    }

    @Override
    public void onChange() {
        Score s = Score.I;
        for (int i = 0; i < 2; i++) {
            tvSets[i].setText(String.valueOf(s.sets[i]));
            tvGames[i].setText(String.valueOf(s.games[i]));
            tvPts[i].setText(s.done ? "" : s.ptTxt(i));
        }
        String m = "";
        if (s.done) m = s.line() + " · " + s.sub();
        else if (s.tb) m = s.tbT == 10 ? "Súper tie-break a 10" : "Tie-break a 7";
        else if (s.pts[0] >= 3 && s.pts[1] >= 3) m = s.line();
        tvMsg.setText(m);
        updating = true;
        cbGold.setChecked(s.gold);
        cbSup.setChecked(s.sup);
        updating = false;
        bFmt.setText(s.fmt == 3 ? "Formato: mejor de 3 sets (toca para cambiar)" : "Formato: 1 set (toca para cambiar)");
    }
}
