package com.example.ampclassic;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private final ArrayList<Track> playlist = new ArrayList<>();
    private MediaPlayer player;
    private int current = -1;
    private TextView title, clock, status, list;
    private SeekBar seek;
    private boolean userSeeking;
    private final android.os.Handler handler = new android.os.Handler();
    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (player != null && player.isPlaying()) {
                if (!userSeeking) seek.setProgress(player.getCurrentPosition());
                clock.setText(time(player.getCurrentPosition()) + " / " + time(player.getDuration()));
            }
            handler.postDelayed(this, 300);
        }
    };

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setStatusBarColor(Color.rgb(13, 20, 23));
        getWindow().setNavigationBarColor(Color.rgb(13, 20, 23));
        buildUi(); handler.post(ticker);
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(16, 20, 16, 16); root.setBackgroundColor(Color.rgb(15, 21, 24)); setContentView(root);
        TextView logo = text("AMP CLASSIC  •  MOBILE PLAYER", 13, Color.rgb(83, 255, 164), true); root.addView(logo);
        View gap = new View(this); root.addView(gap, new LinearLayout.LayoutParams(1, 15));
        LinearLayout panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL); panel.setPadding(16,18,16,14); panel.setBackgroundColor(Color.rgb(28,38,40)); root.addView(panel);
        TextView label = text("NOW PLAYING", 10, Color.rgb(83,255,164), true); panel.addView(label);
        title = text("Elige música para empezar", 19, Color.WHITE, true); title.setPadding(0,12,0,4); panel.addView(title);
        status = text("MP3  •  AUDIO LOCAL", 11, Color.rgb(157,177,170), false); panel.addView(status);
        clock = text("00:00 / 00:00", 12, Color.rgb(83,255,164), true); clock.setGravity(Gravity.RIGHT); panel.addView(clock);
        seek = new SeekBar(this); seek.setMax(1000); panel.addView(seek);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s,int p,boolean u) { if(u && player!=null && player.getDuration()>0) clock.setText(time(p)+" / "+time(player.getDuration())); }
            public void onStartTrackingTouch(SeekBar s) { userSeeking=true; }
            public void onStopTrackingTouch(SeekBar s) { userSeeking=false; if(player!=null) player.seekTo(s.getProgress()); }
        });
        LinearLayout controls = new LinearLayout(this); controls.setGravity(Gravity.CENTER); controls.setPadding(0,12,0,0); panel.addView(controls);
        Button prev = button("|◀"); Button play = button("▶ / ❚❚"); Button next = button("▶|");
        controls.addView(prev); controls.addView(play); controls.addView(next);
        prev.setOnClickListener(v -> playIndex(Math.max(0,current-1)));
        next.setOnClickListener(v -> playIndex(Math.min(playlist.size()-1,current+1)));
        play.setOnClickListener(v -> { if(player==null) { if(!playlist.isEmpty()) playIndex(0); } else if(player.isPlaying()) player.pause(); else player.start(); });
        Button add = button("＋  Añadir canciones"); add.setTextColor(Color.rgb(83,255,164)); add.setOnClickListener(v -> pickAudio());
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1,52); ap.topMargin=14; root.addView(add,ap);
        TextView head = text("LISTA DE REPRODUCCIÓN", 11, Color.rgb(157,177,170), true); head.setPadding(2,20,0,8); root.addView(head);
        list = text("Tu lista está vacía. Añade archivos de audio del dispositivo.",14,Color.rgb(220,230,224),false); list.setPadding(12,14,12,14); list.setBackgroundColor(Color.rgb(22,29,32)); root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        list.setOnClickListener(v -> { if(!playlist.isEmpty()) playIndex(0); });
    }

    private TextView text(String s,int size,int color,boolean bold) { TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setTypeface(Typeface.MONOSPACE,bold?Typeface.BOLD:Typeface.NORMAL); return t; }
    private Button button(String s) { Button b=new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setAllCaps(false); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(45,61,60))); return b; }
    private void pickAudio() { Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("audio/*"); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true); i.addCategory(Intent.CATEGORY_OPENABLE); startActivityForResult(i,10); }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data); if(requestCode!=10 || resultCode!=RESULT_OK || data==null) return;
        if(data.getClipData()!=null) for(int n=0;n<data.getClipData().getItemCount();n++) addTrack(data.getClipData().getItemAt(n).getUri());
        else if(data.getData()!=null) addTrack(data.getData()); refreshList();
    }
    private void addTrack(Uri uri) { try { getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION); } catch(Exception ignored) {} playlist.add(new Track(uri,name(uri))); }
    private String name(Uri uri) { try(Cursor c=getContentResolver().query(uri,null,null,null,null)) { if(c!=null && c.moveToFirst()) { int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if(ix>=0) return c.getString(ix); } } catch(Exception ignored) {} return "Audio"; }
    private void refreshList() { StringBuilder b=new StringBuilder(); for(int i=0;i<playlist.size();i++) b.append(i==current?"▶  ":"    ").append(i+1).append(". ").append(playlist.get(i).name).append("\n"); list.setText(b.length()==0?"Tu lista está vacía. Añade archivos de audio del dispositivo.":b.toString()); }
    private void playIndex(int index) { if(index<0 || index>=playlist.size()) return; release(); current=index; Track t=playlist.get(index); title.setText(t.name); status.setText("ARCHIVO LOCAL  •  PISTA "+(index+1)); refreshList();
        try { player=new MediaPlayer(); player.setDataSource(this,t.uri); player.setOnPreparedListener(mp->{ seek.setMax(mp.getDuration()); mp.start(); }); player.setOnCompletionListener(mp->playIndex(Math.min(playlist.size()-1,current+1))); player.setOnErrorListener((mp,what,extra)->{ Toast.makeText(this,"No se pudo reproducir este archivo",Toast.LENGTH_SHORT).show(); return true; }); player.prepareAsync(); }
        catch(Exception e) { Toast.makeText(this,"No se pudo abrir el audio",Toast.LENGTH_SHORT).show(); }
    }
    private String time(int ms) { int sec=Math.max(0,ms/1000); return String.format(Locale.US,"%02d:%02d",sec/60,sec%60); }
    private void release() { if(player!=null) { try { player.stop(); } catch(Exception ignored) {} player.release(); player=null; } }
    @Override protected void onDestroy() { handler.removeCallbacks(ticker); release(); super.onDestroy(); }
    private static class Track { final Uri uri; final String name; Track(Uri u,String n){uri=u;name=n;} }
}
