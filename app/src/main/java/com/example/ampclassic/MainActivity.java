package com.example.ampclassic;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends Activity {
    private static final int GREEN = Color.rgb(75,255,91), DARK = Color.rgb(8,15,13), FRAME = Color.rgb(104,111,105), INK = Color.rgb(26,31,29);
    private final ArrayList<Track> playlist = new ArrayList<>();
    private MediaPlayer player;
    private int current = -1;
    private boolean repeat = false, shuffle = false, userSeeking = false;
    private TextView songTitle, time, status, rows, playButton, shuffleButton, repeatButton;
    private SeekBar seek;
    private LinearLayout playlistRows;
    private final Handler handler = new Handler();
    private final Runnable ticker = new Runnable() { public void run() {
        if (player != null && player.isPlaying()) {
            if (!userSeeking) seek.setProgress(player.getCurrentPosition());
            time.setText(clock(player.getCurrentPosition()) + " / " + clock(player.getDuration()));
        }
        handler.postDelayed(this,300);
    }};

    @Override public void onCreate(Bundle b) { super.onCreate(b); getWindow().setStatusBarColor(Color.rgb(10,14,12)); getWindow().setNavigationBarColor(Color.rgb(10,14,12)); buildUi(); handler.post(ticker); }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(10,8,10,8); root.setBackgroundColor(Color.rgb(17,21,19));
        root.setOnApplyWindowInsetsListener((v,insets)->{int top,bottom;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.statusBars()|WindowInsets.Type.navigationBars());top=bars.top;bottom=bars.bottom;}else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();}v.setPadding(10,top+8,10,bottom+8);return insets;});setContentView(root);
        LinearLayout playerBox = module(root,"AMP CLASSIC     •     PLAYER");
        TextView lcd = label("♪  NOW PLAYING",11,GREEN,true); playerBox.addView(lcd);
        songTitle = label("Elige música para empezar",17,GREEN,true); songTitle.setSingleLine(true); songTitle.setEllipsize(android.text.TextUtils.TruncateAt.MARQUEE); songTitle.setSelected(true); songTitle.setPadding(0,6,0,2); playerBox.addView(songTitle);
        LinearLayout info = row(playerBox); status=label("LOCAL AUDIO  •  128 kbps",10,GREEN,true); info.addView(status,new LinearLayout.LayoutParams(0,26,1));
        time=label("00:00 / 00:00",11,GREEN,true); time.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL); info.addView(time);
        seek=new SeekBar(this); seek.setMax(1000); seek.setPadding(0,0,0,0); seek.setProgressTintList(ColorStateList.valueOf(GREEN)); seek.setThumbTintList(ColorStateList.valueOf(GREEN)); seek.setProgressBackgroundTintList(ColorStateList.valueOf(Color.rgb(58,67,60))); playerBox.addView(seek,new LinearLayout.LayoutParams(-1,30));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){ public void onProgressChanged(SeekBar s,int p,boolean u){if(u&&player!=null&&player.getDuration()>0)time.setText(clock(p)+" / "+clock(player.getDuration()));} public void onStartTrackingTouch(SeekBar s){userSeeking=true;} public void onStopTrackingTouch(SeekBar s){userSeeking=false;if(player!=null)player.seekTo(s.getProgress());} });
        LinearLayout controls = row(playerBox); controls.setGravity(Gravity.CENTER); controls.setPadding(0,5,0,0);
        addButton(controls,"|◀",()->playIndex(Math.max(0,current-1)),48);
        playButton=addButton(controls,"▶",()->togglePlay(),58);
        addButton(controls,"▶|",()->playNext(),48);
        addButton(controls,"＋ AUDIO",()->pickAudio(),80);

        LinearLayout eqBox=module(root,"WINAMP STYLE     •     EQUALIZER");
        LinearLayout eqHead=row(eqBox); TextView on=label("[ON]  PREAMP",10,GREEN,true); eqHead.addView(on,new LinearLayout.LayoutParams(0,23,1));
        TextView preset=label("PRESET: FLAT  ▾",10,Color.WHITE,true); preset.setGravity(Gravity.CENTER); preset.setBackground(frame(Color.rgb(76,84,78),Color.rgb(26,31,29),3)); eqHead.addView(preset,new LinearLayout.LayoutParams(92,23));
        eqBox.addView(new EqualizerGraphic(this),new LinearLayout.LayoutParams(-1,77));

        LinearLayout listBox=module(root,"WINAMP PLAYLIST"); LinearLayout.LayoutParams listBoxParams=new LinearLayout.LayoutParams(-1,0,1); listBoxParams.bottomMargin=6; listBox.setLayoutParams(listBoxParams);
        LinearLayout listHead=row(listBox); labelInto(listHead,"#  TITLE",10,Color.LTGRAY,true,new LinearLayout.LayoutParams(0,24,1)); labelInto(listHead,"TIME",10,GREEN,true,null);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(false); playlistRows=new LinearLayout(this); playlistRows.setOrientation(LinearLayout.VERTICAL); scroll.addView(playlistRows); listBox.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        TextView empty=label("Añade canciones de tu dispositivo con + AUDIO",12,Color.LTGRAY,false); empty.setPadding(3,10,3,10); playlistRows.addView(empty);
        LinearLayout bottom=row(listBox); bottom.setPadding(0,4,0,0);
        shuffleButton=addButton(bottom,"SHUFFLE",()->{shuffle=!shuffle;toggleStyle(shuffleButton,shuffle);},72);
        repeatButton=addButton(bottom,"REPEAT",()->{repeat=!repeat;toggleStyle(repeatButton,repeat);},64);
        addButton(bottom,"ADD",()->pickAudio(),48); addButton(bottom,"CLEAR",()->clearPlaylist(),54);
    }

    private LinearLayout module(LinearLayout parent,String title) {
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(8,5,8,7); box.setBackground(frame(FRAME,Color.rgb(38,42,40),4));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=6; parent.addView(box,p);
        TextView bar=label(title,10,Color.WHITE,true); bar.setPadding(5,3,5,4); bar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{Color.rgb(111,118,111),Color.rgb(44,50,46)})); box.addView(bar,new LinearLayout.LayoutParams(-1,22));
        return box;
    }
    private LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.MONOSPACE,bold?Typeface.BOLD:Typeface.NORMAL);return t;}
    private void labelInto(LinearLayout p,String s,int size,int color,boolean bold,LinearLayout.LayoutParams lp){TextView t=label(s,size,color,bold);p.addView(t,lp==null?new LinearLayout.LayoutParams(-2,24):lp);}
    private GradientDrawable frame(int stroke,int fill,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{Color.rgb(67,74,68),fill,Color.rgb(26,30,28)});d.setCornerRadius(radius);d.setStroke(1,stroke);return d;}
    private TextView addButton(LinearLayout parent,String s,Runnable action,int width){TextView b=label(s,11,Color.WHITE,true);b.setSingleLine(true);b.setGravity(Gravity.CENTER);b.setPadding(4,5,4,5);b.setBackground(frame(Color.rgb(133,139,132),Color.rgb(49,56,52),3));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(width,-2);p.setMargins(2,0,2,0);parent.addView(b,p);b.setOnClickListener(v->action.run());return b;}
    private void toggleStyle(TextView b,boolean selected){b.setTextColor(selected?GREEN:Color.WHITE);b.setBackground(frame(selected?GREEN:Color.rgb(133,139,132),selected?Color.rgb(29,56,35):Color.rgb(49,56,52),3));}
    private void togglePlay(){if(player==null){if(!playlist.isEmpty())playIndex(0);}else if(player.isPlaying()){player.pause();playButton.setText("▶");}else{player.start();playButton.setText("❚❚");}}
    private void playNext(){if(playlist.isEmpty())return;int n=shuffle?new Random().nextInt(playlist.size()):current+1;if(n>=playlist.size())n=0;playIndex(n);}
    private void pickAudio(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,10);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode!=10||resultCode!=RESULT_OK||data==null)return;if(data.getClipData()!=null)for(int n=0;n<data.getClipData().getItemCount();n++)addTrack(data.getClipData().getItemAt(n).getUri());else if(data.getData()!=null)addTrack(data.getData());refreshList();}
    private void addTrack(Uri uri){try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}playlist.add(new Track(uri,name(uri)));}
    private String name(Uri uri){try(Cursor c=getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(ix>=0)return c.getString(ix);}}catch(Exception ignored){}return "Audio";}
    private void refreshList(){playlistRows.removeAllViews();if(playlist.isEmpty()){TextView e=label("Añade canciones de tu dispositivo con + AUDIO",12,Color.LTGRAY,false);e.setPadding(3,10,3,10);playlistRows.addView(e);return;}for(int i=0;i<playlist.size();i++){final int ix=i;TextView item=label(String.format(Locale.getDefault(),"%d. %s",i+1,playlist.get(i).name),13,i==current?Color.WHITE:GREEN,true);item.setSingleLine(true);item.setEllipsize(android.text.TextUtils.TruncateAt.END);item.setPadding(5,5,4,5);item.setBackgroundColor(i==current?Color.rgb(50,63,52):Color.TRANSPARENT);playlistRows.addView(item,new LinearLayout.LayoutParams(-1,-2));item.setOnClickListener(v->playIndex(ix));}}
    private void clearPlaylist(){release();playlist.clear();current=-1;songTitle.setText("Elige música para empezar");playButton.setText("▶");time.setText("00:00 / 00:00");seek.setProgress(0);refreshList();}
    private void playIndex(int index){if(index<0||index>=playlist.size())return;release();current=index;Track t=playlist.get(index);songTitle.setText(t.name);status.setText("LOCAL AUDIO  •  TRACK "+(index+1));playButton.setText("❚❚");refreshList();try{player=new MediaPlayer();player.setDataSource(this,t.uri);player.setOnPreparedListener(mp->{seek.setMax(mp.getDuration());mp.start();});player.setOnCompletionListener(mp->{if(repeat)playIndex(current);else playNext();});player.setOnErrorListener((mp,w,e)->{Toast.makeText(this,"No se pudo reproducir este archivo",Toast.LENGTH_SHORT).show();playButton.setText("▶");return true;});player.prepareAsync();}catch(Exception e){Toast.makeText(this,"No se pudo abrir el audio",Toast.LENGTH_SHORT).show();}}
    private String clock(int ms){int s=Math.max(0,ms/1000);return String.format(Locale.US,"%02d:%02d",s/60,s%60);}
    private void release(){if(player!=null){try{player.stop();}catch(Exception ignored){}player.release();player=null;}}
    @Override protected void onDestroy(){handler.removeCallbacks(ticker);release();super.onDestroy();}
    private static class Track{final Uri uri;final String name;Track(Uri u,String n){uri=u;name=n;}}
    private static class EqualizerGraphic extends View {
        private final Paint p=new Paint(3); private final String[] freq={"60","170","310","600","1K","3K","6K","12K"};
        EqualizerGraphic(Activity a){super(a);setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),step=w/freq.length;for(int i=0;i<freq.length;i++){float x=step*(i+.5f);p.setColor(Color.rgb(37,44,39));p.setStrokeWidth(3);c.drawLine(x,5,x,h-15,p);p.setColor(Color.rgb(130,138,129));p.setStrokeWidth(12);float y=h*(.37f+(i%3)*.035f);c.drawLine(x-6,y,x+6,y,p);p.setColor(GREEN);p.setTextSize(8);p.setTypeface(Typeface.MONOSPACE);c.drawText(freq[i],x-9,h-1,p);}} 
        @Override public boolean onTouchEvent(MotionEvent e){return true;}
    }
}
