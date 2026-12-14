package com.concept43.padel;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;

/** Estado y reglas del marcador de pádel (compartido entre pantalla y servicio). */
public class Score {

    public interface Listener {
        void onChange();
    }

    public static final Score I = new Score();

    public int[] sets = new int[2];
    public int[] games = new int[2];
    public int[] pts = new int[2];
    public boolean tb, done;
    public int tbT = 7, winner;
    public final ArrayList<String> log = new ArrayList<>();

    public boolean gold = true, sup = true;
    public int fmt = 3;

    private final ArrayList<String> hist = new ArrayList<>();
    private final ArrayList<Listener> listeners = new ArrayList<>();
    private SharedPreferences sp;

    public synchronized void init(Context c) {
        if (sp != null) return;
        sp = c.getApplicationContext().getSharedPreferences("padel", Context.MODE_PRIVATE);
        gold = sp.getBoolean("gold", true);
        sup = sp.getBoolean("sup", true);
        fmt = sp.getInt("fmt", 3);
        String s = sp.getString("snap", null);
        if (s != null) {
            try {
                restore(s);
            } catch (Exception e) {
                reset();
            }
        }
        String h = sp.getString("hist", "");
        if (h != null && !h.isEmpty()) {
            for (String x : h.split("~")) {
                if (!x.isEmpty()) hist.add(x);
            }
        }
    }

    public void addListener(Listener l) {
        if (!listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    private void changed() {
        save();
        for (Listener l : new ArrayList<>(listeners)) l.onChange();
    }

    private void reset() {
        sets = new int[2];
        games = new int[2];
        pts = new int[2];
        tb = false;
        done = false;
        tbT = 7;
        winner = 0;
        log.clear();
    }

    private String snap() {
        StringBuilder b = new StringBuilder();
        b.append(sets[0]).append(',').append(sets[1]).append(',')
                .append(games[0]).append(',').append(games[1]).append(',')
                .append(pts[0]).append(',').append(pts[1]).append(',')
                .append(tb ? 1 : 0).append(',').append(tbT).append(',')
                .append(done ? 1 : 0).append(',').append(winner).append('|');
        for (int i = 0; i < log.size(); i++) {
            if (i > 0) b.append(';');
            b.append(log.get(i));
        }
        return b.toString();
    }

    private void restore(String s) {
        String[] p = s.split("\\|", -1);
        String[] n = p[0].split(",");
        sets[0] = Integer.parseInt(n[0]);
        sets[1] = Integer.parseInt(n[1]);
        games[0] = Integer.parseInt(n[2]);
        games[1] = Integer.parseInt(n[3]);
        pts[0] = Integer.parseInt(n[4]);
        pts[1] = Integer.parseInt(n[5]);
        tb = n[6].equals("1");
        tbT = Integer.parseInt(n[7]);
        done = n[8].equals("1");
        winner = Integer.parseInt(n[9]);
        log.clear();
        if (p.length > 1 && !p[1].isEmpty()) {
            for (String x : p[1].split(";")) log.add(x);
        }
    }

    private void save() {
        if (sp == null) return;
        sp.edit()
                .putString("snap", snap())
                .putString("hist", String.join("~", hist))
                .putBoolean("gold", gold)
                .putBoolean("sup", sup)
                .putInt("fmt", fmt)
                .apply();
    }

    public void setOptions(boolean g, boolean s, int f) {
        gold = g;
        sup = s;
        fmt = f;
        changed();
    }

    public void newMatch() {
        reset();
        hist.clear();
        changed();
    }

    public void undo() {
        if (hist.isEmpty()) {
            changed();
            return;
        }
        restore(hist.remove(hist.size() - 1));
        changed();
    }

    public void point(int t) {
        if (done) return;
        hist.add(snap());
        if (hist.size() > 300) hist.remove(0);
        int o = 1 - t;
        pts[t]++;
        if (tb) {
            if (pts[t] >= tbT && pts[t] - pts[o] >= 2) {
                String sc;
                if (tbT == 10) {
                    sc = pts[0] + "-" + pts[1] + " (STB)";
                } else {
                    games[t]++;
                    sc = games[0] + "-" + games[1];
                }
                pts = new int[2];
                winSet(t, sc);
            }
        } else {
            boolean win = gold ? pts[t] >= 4 : (pts[t] >= 4 && pts[t] - pts[o] >= 2);
            if (win) {
                games[t]++;
                pts = new int[2];
                if (games[t] >= 6 && games[t] - games[o] >= 2) {
                    winSet(t, games[0] + "-" + games[1]);
                } else if (games[0] == 6 && games[1] == 6) {
                    tb = true;
                    tbT = 7;
                }
            }
        }
        changed();
    }

    private void winSet(int t, String score) {
        sets[t]++;
        log.add(score);
        int need = fmt == 1 ? 1 : 2;
        if (sets[t] >= need) {
            done = true;
            winner = t;
            return;
        }
        games = new int[2];
        pts = new int[2];
        tb = false;
        tbT = 7;
        if (fmt == 3 && sup && sets[0] == 1 && sets[1] == 1) {
            tb = true;
            tbT = 10;
        }
    }

    /** Texto del punto de un equipo. */
    public String ptTxt(int t) {
        if (tb) return String.valueOf(pts[t]);
        int a = pts[0], b = pts[1];
        String[] m = {"0", "15", "30", "40"};
        if (a >= 3 && b >= 3) {
            if (gold || a == b) return "40";
            return (t == 0 ? a > b : b > a) ? "AD" : "40";
        }
        return m[Math.min(pts[t], 3)];
    }

    /** Línea principal (va como título en el reloj). */
    public String line() {
        if (done) return (winner == 1 ? "Ellos" : "Nosotros") + " ganan";
        if (tb) return (tbT == 10 ? "STB " : "TB ") + pts[0] + "-" + pts[1];
        if (pts[0] >= 3 && pts[1] >= 3) {
            if (gold) return "PUNTO ORO";
            if (pts[0] == pts[1]) return "IGUALES";
            return pts[0] > pts[1] ? "AD Nosotros" : "AD Ellos";
        }
        return ptTxt(0) + "-" + ptTxt(1);
    }

    /** Segunda línea (artista en el reloj). */
    public String sub() {
        if (done) return "Sets " + sets[0] + "-" + sets[1] + " (" + String.join(", ", log) + ")";
        return "Juegos " + games[0] + "-" + games[1] + " · Sets " + sets[0] + "-" + sets[1];
    }
}
