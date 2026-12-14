package com.concept43.padel;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.IBinder;

/**
 * Servicio en primer plano: crea una sesión de música (con un audio inaudible)
 * para que el reloj la controle, y publica el marcador como título de la canción.
 */
public class ScoreService extends Service implements Score.Listener {

    static final String CH = "padel_marcador";
    static final String A_US = "padel.us";
    static final String A_THEM = "padel.them";
    static final String A_UNDO = "padel.undo";
    static final String A_STOP = "padel.stop";
    static final int NID = 43;

    private MediaSession ms;
    private AudioTrack track;
    private AudioManager am;
    private AudioFocusRequest focusReq;

    @Override
    public void onCreate() {
        super.onCreate();
        Score.I.init(this);

        NotificationChannel ch = new NotificationChannel(CH, "Marcador de pádel", NotificationManager.IMPORTANCE_LOW);
        ch.setSound(null, null);
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);

        ms = new MediaSession(this, "PadelMarcador");
        ms.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS | MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        ms.setCallback(new MediaSession.Callback() {
            @Override public void onSkipToNext() { Score.I.point(0); refresh(); }
            @Override public void onSkipToPrevious() { Score.I.point(1); refresh(); }
            @Override public void onFastForward() { Score.I.point(0); refresh(); }
            @Override public void onRewind() { Score.I.point(1); refresh(); }
            @Override public void onPlay() { Score.I.undo(); refresh(); }
            @Override public void onPause() { Score.I.undo(); refresh(); }
        });
        ms.setActive(true);

        startSilentAudio();
        Score.I.addListener(this);
        refresh();
    }

    @Override
    public int onStartCommand(Intent i, int flags, int startId) {
        Notification n = buildNotification();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NID, n);
        }
        if (i != null && i.getAction() != null) {
            switch (i.getAction()) {
                case A_US: Score.I.point(0); break;
                case A_THEM: Score.I.point(1); break;
                case A_UNDO: Score.I.undo(); break;
                case A_STOP:
                    stopForeground(true);
                    stopSelf();
                    return START_NOT_STICKY;
                default: break;
            }
        }
        refresh();
        return START_STICKY;
    }

    @Override
    public void onChange() {
        refresh();
    }

    private void startSilentAudio() {
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build();
        try {
            focusReq = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setOnAudioFocusChangeListener(change -> { })
                    .build();
            am.requestAudioFocus(focusReq);
        } catch (Exception ignored) { }

        try {
            int sr = 8000;
            short[] buf = new short[sr * 2];
            for (int k = 0; k < buf.length; k++) buf[k] = (short) ((k % 2 == 0) ? 1 : -1);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(buf.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            track.write(buf, 0, buf.length);
            track.setLoopPoints(0, buf.length, -1);
            track.play();
        } catch (Exception ignored) { }
    }

    /** Actualiza título del reloj, estado de reproducción y notificación. */
    private void refresh() {
        if (ms == null) return;
        Score s = Score.I;
        ms.setMetadata(new MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, s.line())
                .putString(MediaMetadata.METADATA_KEY_ARTIST, s.sub())
                .putString(MediaMetadata.METADATA_KEY_ALBUM, "Pádel")
                .build());
        ms.setPlaybackState(new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE
                        | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SKIP_TO_NEXT
                        | PlaybackState.ACTION_SKIP_TO_PREVIOUS | PlaybackState.ACTION_FAST_FORWARD
                        | PlaybackState.ACTION_REWIND)
                .setState(PlaybackState.STATE_PLAYING, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
                .build());
        if (track != null && track.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) {
            try { track.play(); } catch (Exception ignored) { }
        }
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(NID, buildNotification());
    }

    private PendingIntent act(String action, int code) {
        Intent i = new Intent(this, ScoreService.class).setAction(action);
        return PendingIntent.getService(this, code, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private Notification buildNotification() {
        Score s = Score.I;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b = new Notification.Builder(this, CH)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(s.line())
                .setContentText(s.sub())
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, android.R.drawable.ic_media_next), "Nosotros", act(A_US, 1)).build())
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, android.R.drawable.ic_media_previous), "Ellos", act(A_THEM, 2)).build())
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(this, android.R.drawable.ic_menu_revert), "Deshacer", act(A_UNDO, 3)).build());
        Notification.MediaStyle style = new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2);
        if (ms != null) style.setMediaSession(ms.getSessionToken());
        b.setStyle(style);
        return b.build();
    }

    @Override
    public void onDestroy() {
        Score.I.removeListener(this);
        if (ms != null) {
            ms.setActive(false);
            ms.release();
            ms = null;
        }
        if (track != null) {
            try { track.stop(); } catch (Exception ignored) { }
            track.release();
            track = null;
        }
        if (am != null && focusReq != null) am.abandonAudioFocusRequest(focusReq);
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
