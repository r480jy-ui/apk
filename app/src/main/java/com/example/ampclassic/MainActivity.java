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
    private TextView songTitle, time, status, playButton, shuffleButton, repeatButton, eqHeader;
    private SeekBar seek;
    private LinearLayout playlistRows, playlistActions;
    private View eqGraphic;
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
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(12,8,12,8);root.setBackgroundColor(Color.rgb(15,20,19));
        root.setOnApplyWindowInsetsListener((v,insets)->{int top,bottom;if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.statusBars()|WindowInsets.Type.navigationBars());top=bars.top;bottom=bars.bottom;}else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();}v.setPadding(12,top+8,12,bottom+8);return insets;});setContentView(root);

        LinearLayout playerBox=module(root,"AMP CLASSIC  ·  REPRODUCTOR");
        TextView now=label("REPRODUCIENDO",12,GREEN,true);now.setPadding(2,8,2,0);playerBox.addView(now);
        songTitle=label("Elige una canción",21,Color.WHITE,true);songTitle.setMaxLines(2);songTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);songTitle.setPadding(2,5,2,2);playerBox.addView(songTitle);
        LinearLayout info=row(playerBox);status=label("Audio local",13,Color.LTGRAY,false);info.addView(status,new LinearLayout.LayoutParams(0,36,1));
        time=label("00:00 / 00:00",13,GREEN,true);time.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);time.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);info.addView(time);
        seek=new SeekBar(this);seek.setMax(1000);seek.setPadding(0,0,0,0);seek.setProgressTintList(ColorStateList.valueOf(GREEN));seek.setThumbTintList(ColorStateList.valueOf(GREEN));seek.setProgressBackgroundTintList(ColorStateList.valueOf(Color.rgb(74,83,77)));playerBox.addView(seek,new LinearLayout.LayoutParams(-1,48));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if(u&&player!=null&&player.getDuration()>0)time.setText(clock(p)+" / "+clock(player.getDuration()));}public void onStartTrackingTouch(SeekBar s){userSeeking=true;}public void onStopTrackingTouch(SeekBar s){userSeeking=false;if(player!=null)player.seekTo(s.getProgress());}});
        LinearLayout controls=row(playerBox);controls.setPadding(0,4,0,6);
        addFlexButton(controls,"⏮",()->playIndex(Math.max(0,current-1)),1,false);
        playButton=addFlexButton(controls,"▶  REPRODUCIR",()->togglePlay(),1.35f,true);
        addFlexButton(controls,"⏭",()->playNext(),1,false);
        TextView addMusic=addWideButton(playerBox,"＋  AÑADIR CANCIONES",()->pickAudio(),true);LinearLayout.LayoutParams addParams=(LinearLayout.LayoutParams)addMusic.getLayoutParams();addParams.topMargin=4;addMusic.setLayoutParams(addParams);

        LinearLayout eqBox=module(root,"ECUALIZADOR  ·  TOCA PARA MOSTRAR");eqHeader=(TextView)eqBox.getChildAt(0);eqGraphic=new EqualizerGraphic(this);eqGraphic.setVisibility(View.GONE);eqBox.addView(eqGraphic,new LinearLayout.LayoutParams(-1,88));
        eqHeader.setOnClickListener(v->{boolean show=eqGraphic.getVisibility()!=View.VISIBLE;eqGraphic.setVisibility(show?View.VISIBLE:View.GONE);eqHeader.setText(show?"ECUALIZADOR  ·  TOCA PARA OCULTAR":"ECUALIZADOR  ·  TOCA PARA MOSTRAR");});

        LinearLayout listBox=module(root,"LISTA DE REPRODUCCIÓN");LinearLayout.LayoutParams listParams=new LinearLayout.LayoutParams(-1,0,1);listParams.bottomMargin=4;listBox.setLayoutParams(listParams);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);playlistRows=new LinearLayout(this);playlistRows.setOrientation(LinearLayout.VERTICAL);playlistRows.setPadding(2,4,2,4);scroll.addView(playlistRows,new ScrollView.LayoutParams(-1,-2));listBox.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        playlistActions=row(listBox);playlistActions.setPadding(0,6,0,0);
        shuffleButton=addFlexButton(playlistActions,"ALEATORIO",()->{shuffle=!shuffle;toggleStyle(shuffleButton,shuffle);},1,false);
        repeatButton=addFlexButton(playlistActions,"REPETIR",()->{repeat=!repeat;toggleStyle(repeatButton,repeat);},1,false);
        addFlexButton(playlistActions,"VACIAR",()->clearPlaylist(),1,false);
        refreshList();
    }

    private LinearLayout module(LinearLayout parent,String title) {
        LinearLayout box=new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(10,6,10,10); box.setBackground(frame(FRAME,Color.rgb(30,37,34),7));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=6; parent.addView(box,p);
        TextView bar=label(title,12,Color.WHITE,true);bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(10,0,10,0);bar.setMinHeight(38);bar.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{Color.rgb(70,80,73),Color.rgb(42,50,45)}));box.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        return box;
    }
    private LinearLayout row(LinearLayout parent){LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);parent.addView(r,new LinearLayout.LayoutParams(-1,-2));return r;}
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));return t;}
    private void labelInto(LinearLayout p,String s,int size,int color,boolean bold,LinearLayout.LayoutParams lp){TextView t=label(s,size,color,bold);p.addView(t,lp==null?new LinearLayout.LayoutParams(-2,24):lp);}
    private GradientDrawable frame(int stroke,int fill,int radius){GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{Color.rgb(67,74,68),fill,Color.rgb(26,30,28)});d.setCornerRadius(radius);d.setStroke(1,stroke);return d;}
    private TextView addFlexButton(LinearLayout parent,String s,Runnable action,float weight,boolean accent){TextView b=label(s,14,accent?Color.rgb(8,28,12):Color.WHITE,true);b.setSingleLine(true);b.setGravity(Gravity.CENTER);b.setMinHeight(54);b.setPadding(8,8,8,8);b.setBackground(frame(accent?GREEN:Color.rgb(112,126,116),accent?Color.rgb(86,228,101):Color.rgb(45,56,49),6));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,weight);p.setMargins(4,0,4,0);parent.addView(b,p);b.setOnClickListener(v->action.run());return b;}
    private TextView addWideButton(LinearLayout parent,String s,Runnable action,boolean accent){TextView b=label(s,15,accent?Color.rgb(8,28,12):Color.WHITE,true);b.setSingleLine(true);b.setGravity(Gravity.CENTER);b.setMinHeight(56);b.setPadding(10,10,10,10);b.setBackground(frame(accent?GREEN:Color.rgb(112,126,116),accent?Color.rgb(86,228,101):Color.rgb(45,56,49),6));parent.addView(b,new LinearLayout.LayoutParams(-1,-2));b.setOnClickListener(v->action.run());return b;}
    private void toggleStyle(TextView b,boolean selected){b.setTextColor(selected?GREEN:Color.WHITE);b.setBackground(frame(selected?GREEN:Color.rgb(133,139,132),selected?Color.rgb(29,56,35):Color.rgb(49,56,52),3));}
    private void togglePlay(){if(player==null){if(!playlist.isEmpty())playIndex(0);}else if(player.isPlaying()){player.pause();playButton.setText("▶");}else{player.start();playButton.setText("❚❚");}}
    private void playNext(){if(playlist.isEmpty())return;int n=shuffle?new Random().nextInt(playlist.size()):current+1;if(n>=playlist.size())n=0;playIndex(n);}
    private void pickAudio(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,10);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode!=10||resultCode!=RESULT_OK||data==null)return;if(data.getClipData()!=null)for(int n=0;n<data.getClipData().getItemCount();n++)addTrack(data.getClipData().getItemAt(n).getUri());else if(data.getData()!=null)addTrack(data.getData());refreshList();}
    private void addTrack(Uri uri){try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}playlist.add(new Track(uri,name(uri)));}
    private String name(Uri uri){try(Cursor c=getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(ix>=0)return c.getString(ix);}}catch(Exception ignored){}return "Audio";}
    private void refreshList(){playlistRows.removeAllViews();if(playlistActions!=null)playlistActions.setVisibility(playlist.isEmpty()?View.GONE:View.VISIBLE);if(playlist.isEmpty()){LinearLayout empty=new LinearLayout(this);empty.setOrientation(LinearLayout.VERTICAL);empty.setGravity(Gravity.CENTER);TextView note=label("♫",36,GREEN,true);note.setGravity(Gravity.CENTER);empty.addView(note,new LinearLayout.LayoutParams(-1,-2));TextView msg=label("Tu música aparecerá aquí",16,Color.WHITE,true);msg.setGravity(Gravity.CENTER);msg.setPadding(4,8,4,4);empty.addView(msg,new LinearLayout.LayoutParams(-1,-2));TextView hint=label("Toca «Añadir canciones» para empezar",14,Color.LTGRAY,false);hint.setGravity(Gravity.CENTER);hint.setPadding(4,4,4,12);empty.addView(hint,new LinearLayout.LayoutParams(-1,-2));playlistRows.addView(empty,new LinearLayout.LayoutParams(-1,-1));return;}for(int i=0;i<playlist.size();i++){final int ix=i;TextView item=label(String.format(Locale.getDefault(),"%d   %s",i+1,playlist.get(i).name),16,i==current?Color.WHITE:GREEN,true);item.setSingleLine(true);item.setEllipsize(android.text.TextUtils.TruncateAt.END);item.setGravity(Gravity.CENTER_VERTICAL);item.setMinHeight(54);item.setPadding(12,6,10,6);item.setBackground(frame(i==current?GREEN:Color.rgb(53,66,57),i==current?Color.rgb(40,61,44):Color.rgb(24,30,27),5));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,3,0,3);playlistRows.addView(item,p);item.setOnClickListener(v->playIndex(ix));}}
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
