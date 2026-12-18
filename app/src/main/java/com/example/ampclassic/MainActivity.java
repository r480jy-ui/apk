package com.example.ampclassic;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;
import android.media.audiofx.Equalizer;
import android.media.MediaMetadataRetriever;

public class MainActivity extends Activity {
    private static final int GREEN = Color.rgb(75,255,91), DARK = Color.rgb(8,15,13), FRAME = Color.rgb(104,111,105), INK = Color.rgb(26,31,29);
    private final ArrayList<Track> playlist = new ArrayList<>();
    private MediaPlayer player;
    private int current = -1;
    private boolean repeat = false, shuffle = false, userSeeking = false;
    private TextView songTitle, time, status, playButton, shuffleButton, repeatButton, eqHeader, artFallback;
    private SeekBar seek;
    private LinearLayout playlistRows, playlistActions;
    private View eqGraphic;
    private ImageView artwork;
    private Equalizer equalizer;
    private EqualizerGraphic eqView;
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
        TextView now=label("REPRODUCIENDO",12,GREEN,true);now.setPadding(2,8,2,4);playerBox.addView(now);
        LinearLayout albumRow=row(playerBox);FrameLayout artFrame=new FrameLayout(this);artFrame.setBackground(frame(GREEN,Color.rgb(20,35,25),7));
        artFallback=label("♫",38,GREEN,true);artFallback.setGravity(Gravity.CENTER);artFrame.addView(artFallback,new FrameLayout.LayoutParams(-1,-1));
        artwork=new ImageView(this);artwork.setScaleType(ImageView.ScaleType.CENTER_CROP);artwork.setVisibility(View.GONE);artFrame.addView(artwork,new FrameLayout.LayoutParams(-1,-1));
        albumRow.addView(artFrame,new LinearLayout.LayoutParams(dp(92),dp(92)));
        LinearLayout trackInfo=new LinearLayout(this);trackInfo.setOrientation(LinearLayout.VERTICAL);trackInfo.setPadding(12,0,0,0);albumRow.addView(trackInfo,new LinearLayout.LayoutParams(0,-2,1));
        songTitle=label("Elige una canción",19,Color.WHITE,true);songTitle.setMaxLines(3);songTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);trackInfo.addView(songTitle,new LinearLayout.LayoutParams(-1,0,1));
        status=label("Audio local",13,Color.LTGRAY,false);trackInfo.addView(status);
        time=label("00:00 / 00:00",13,GREEN,true);time.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);time.setPadding(0,5,0,0);trackInfo.addView(time);
        seek=new SeekBar(this);seek.setMax(1000);seek.setPadding(0,0,0,0);seek.setProgressTintList(ColorStateList.valueOf(GREEN));seek.setThumbTintList(ColorStateList.valueOf(GREEN));seek.setProgressBackgroundTintList(ColorStateList.valueOf(Color.rgb(74,83,77)));playerBox.addView(seek,new LinearLayout.LayoutParams(-1,48));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if(u&&player!=null&&player.getDuration()>0)time.setText(clock(p)+" / "+clock(player.getDuration()));}public void onStartTrackingTouch(SeekBar s){userSeeking=true;}public void onStopTrackingTouch(SeekBar s){userSeeking=false;if(player!=null)player.seekTo(s.getProgress());}});
        LinearLayout controls=row(playerBox);controls.setPadding(0,4,0,6);
        addFlexButton(controls,"⏮",()->playIndex(Math.max(0,current-1)),1,false);
        playButton=addFlexButton(controls,"▶  REPRODUCIR",()->togglePlay(),1.35f,true);
        addFlexButton(controls,"⏭",()->playNext(),1,false);
        TextView addMusic=addWideButton(playerBox,"＋  AÑADIR CANCIONES",()->pickAudio(),true);LinearLayout.LayoutParams addParams=(LinearLayout.LayoutParams)addMusic.getLayoutParams();addParams.topMargin=4;addMusic.setLayoutParams(addParams);

        LinearLayout eqBox=module(root,"ECUALIZADOR  ·  TOCA PARA MOSTRAR");eqHeader=(TextView)eqBox.getChildAt(0);eqView=new EqualizerGraphic(this);eqGraphic=eqView;eqGraphic.setVisibility(View.GONE);eqBox.addView(eqGraphic,new LinearLayout.LayoutParams(-1,dp(142)));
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
    private void togglePlay(){if(player==null){if(!playlist.isEmpty())playIndex(0);}else if(player.isPlaying()){player.pause();playButton.setText("▶  REPRODUCIR");}else{player.start();playButton.setText("❚❚  PAUSAR");}}
    private void playNext(){if(playlist.isEmpty())return;int n=shuffle?new Random().nextInt(playlist.size()):current+1;if(n>=playlist.size())n=0;playIndex(n);}
    private void pickAudio(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,10);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode!=10||resultCode!=RESULT_OK||data==null)return;if(data.getClipData()!=null)for(int n=0;n<data.getClipData().getItemCount();n++)addTrack(data.getClipData().getItemAt(n).getUri());else if(data.getData()!=null)addTrack(data.getData());refreshList();}
    private void addTrack(Uri uri){try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}playlist.add(new Track(uri,name(uri)));}
    private String name(Uri uri){try(Cursor c=getContentResolver().query(uri,null,null,null,null)){if(c!=null&&c.moveToFirst()){int ix=c.getColumnIndex(OpenableColumns.DISPLAY_NAME);if(ix>=0)return c.getString(ix);}}catch(Exception ignored){}return "Audio";}
    private void refreshList(){playlistRows.removeAllViews();if(playlistActions!=null)playlistActions.setVisibility(playlist.isEmpty()?View.GONE:View.VISIBLE);if(playlist.isEmpty()){LinearLayout empty=new LinearLayout(this);empty.setOrientation(LinearLayout.VERTICAL);empty.setGravity(Gravity.CENTER);TextView note=label("♫",36,GREEN,true);note.setGravity(Gravity.CENTER);empty.addView(note,new LinearLayout.LayoutParams(-1,-2));TextView msg=label("Tu música aparecerá aquí",16,Color.WHITE,true);msg.setGravity(Gravity.CENTER);msg.setPadding(4,8,4,4);empty.addView(msg,new LinearLayout.LayoutParams(-1,-2));TextView hint=label("Toca «Añadir canciones» para empezar",14,Color.LTGRAY,false);hint.setGravity(Gravity.CENTER);hint.setPadding(4,4,4,12);empty.addView(hint,new LinearLayout.LayoutParams(-1,-2));playlistRows.addView(empty,new LinearLayout.LayoutParams(-1,-1));return;}for(int i=0;i<playlist.size();i++){final int ix=i;TextView item=label(String.format(Locale.getDefault(),"%d   %s",i+1,playlist.get(i).name),16,i==current?Color.WHITE:GREEN,true);item.setSingleLine(true);item.setEllipsize(android.text.TextUtils.TruncateAt.END);item.setGravity(Gravity.CENTER_VERTICAL);item.setMinHeight(54);item.setPadding(12,6,10,6);item.setBackground(frame(i==current?GREEN:Color.rgb(53,66,57),i==current?Color.rgb(40,61,44):Color.rgb(24,30,27),5));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.setMargins(0,3,0,3);playlistRows.addView(item,p);item.setOnClickListener(v->playIndex(ix));}}
    private void clearPlaylist(){release();playlist.clear();current=-1;songTitle.setText("Elige una canción");status.setText("Audio local");showFallbackArt();playButton.setText("▶  REPRODUCIR");time.setText("00:00 / 00:00");seek.setProgress(0);refreshList();}
    private void playIndex(int index){if(index<0||index>=playlist.size())return;release();current=index;Track t=playlist.get(index);songTitle.setText(t.name);status.setText("Audio local  ·  Pista "+(index+1));playButton.setText("❚❚  PAUSAR");seek.setProgress(0);time.setText("00:00 / 00:00");showFallbackArt();loadArtwork(t.uri);refreshList();try{player=new MediaPlayer();player.setDataSource(this,t.uri);player.setOnPreparedListener(mp->{try{equalizer=new Equalizer(0,mp.getAudioSessionId());equalizer.setEnabled(true);eqView.attach(equalizer);}catch(Exception ex){equalizer=null;eqView.attach(null);Toast.makeText(this,"El ecualizador no está disponible para esta pista",Toast.LENGTH_LONG).show();}seek.setMax(mp.getDuration());mp.start();});player.setOnCompletionListener(mp->{if(repeat)playIndex(current);else playNext();});player.setOnErrorListener((mp,w,e)->{Toast.makeText(this,"No se pudo reproducir este archivo",Toast.LENGTH_SHORT).show();playButton.setText("▶  REPRODUCIR");return true;});player.prepareAsync();}catch(Exception e){Toast.makeText(this,"No se pudo abrir el audio",Toast.LENGTH_SHORT).show();}}
    private void showFallbackArt(){if(artwork!=null){artwork.setImageDrawable(null);artwork.setVisibility(View.GONE);}if(artFallback!=null)artFallback.setVisibility(View.VISIBLE);}
    private void loadArtwork(Uri uri){new Thread(()->{Bitmap cover=null;MediaMetadataRetriever retriever=new MediaMetadataRetriever();try{retriever.setDataSource(getApplicationContext(),uri);byte[] bytes=retriever.getEmbeddedPicture();if(bytes!=null){BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);int sample=1;while(bounds.outWidth/sample>640||bounds.outHeight/sample>640)sample*=2;BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=sample;cover=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);}}catch(Exception ignored){}finally{try{retriever.release();}catch(Exception ignored){}}Bitmap result=cover;runOnUiThread(()->{if(current<0||!playlist.get(current).uri.equals(uri))return;if(result!=null){artwork.setImageBitmap(result);artwork.setVisibility(View.VISIBLE);artFallback.setVisibility(View.GONE);}});}).start();}
    private int dp(float value){return (int)(value*getResources().getDisplayMetrics().density+.5f);}
    private String clock(int ms){int s=Math.max(0,ms/1000);return String.format(Locale.US,"%02d:%02d",s/60,s%60);}
    private void release(){if(equalizer!=null){try{equalizer.release();}catch(Exception ignored){}equalizer=null;if(eqView!=null)eqView.attach(null);}if(player!=null){try{player.stop();}catch(Exception ignored){}player.release();player=null;}}
    @Override protected void onDestroy(){handler.removeCallbacks(ticker);release();super.onDestroy();}
    private static class Track{final Uri uri;final String name;Track(Uri u,String n){uri=u;name=n;}}
    private static class EqualizerGraphic extends View {
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        private Equalizer audioEq;
        private short[] levels=new short[8];
        private short minLevel=-1200,maxLevel=1200;
        private int selected=-1;
        private boolean userChanged=false;
        private final String[] fallbackFreq={"60","170","310","600","1k","3k","6k","12k"};
        EqualizerGraphic(Activity a){super(a);setFocusable(true);setContentDescription("Ecualizador. Arrastra los controles hacia arriba o abajo para ajustar el sonido.");}
        void attach(Equalizer eq){audioEq=eq;if(eq!=null){try{short count=eq.getNumberOfBands();short[] range=eq.getBandLevelRange();minLevel=range[0];maxLevel=range[1];short[] previous=levels;levels=new short[count];for(int i=0;i<count;i++){if(userChanged&&previous.length>0){int old=Math.min(previous.length-1,Math.round(i*(previous.length-1f)/Math.max(1,count-1)));levels[i]=(short)Math.max(minLevel,Math.min(maxLevel,previous[old]));eq.setBandLevel((short)i,levels[i]);}else levels[i]=eq.getBandLevel((short)i);}}catch(Exception ignored){audioEq=null;}}invalidate();}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float density=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight(),left=dp(22,density),right=w-dp(22,density),top=dp(28,density),bottom=h-dp(30,density);int count=levels.length;if(count==0)return;float step=(right-left)/count;
            p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setTextSize(dp(11,density));p.setColor(Color.LTGRAY);c.drawText("ARRASTRA LAS BARRAS",left,dp(15,density),p);
            for(int i=0;i<count;i++){float x=left+step*(i+.5f),fraction=(levels[i]-minLevel)/(float)Math.max(1,maxLevel-minLevel),y=bottom-fraction*(bottom-top);
                p.setColor(Color.rgb(75,90,78));p.setStrokeWidth(dp(3,density));c.drawLine(x,top,x,bottom,p);
                p.setColor(Color.rgb(37,46,40));p.setStrokeWidth(dp(1,density));c.drawLine(x-dp(9,density),top,x+dp(9,density),top,p);c.drawLine(x-dp(9,density),bottom,x+dp(9,density),bottom,p);
                p.setColor(GREEN);c.drawRoundRect(x-dp(15,density),y-dp(8,density),x+dp(15,density),y+dp(8,density),dp(4,density),dp(4,density),p);
                p.setColor(Color.WHITE);p.setTextSize(dp(10,density));String label=frequency(i);float tw=p.measureText(label);c.drawText(label,x-tw/2,h-dp(5,density),p);
            }
        }
        private String frequency(int band){if(audioEq!=null){try{int hz=audioEq.getCenterFreq((short)band)/1000;if(hz>=1000)return String.format(Locale.US,"%.1fk",hz/1000f);return String.valueOf(hz);}catch(Exception ignored){}}return fallbackFreq[Math.min(band,fallbackFreq.length-1)];}
        private void selectBand(float x,float y){float density=getResources().getDisplayMetrics().density,left=dp(22,density),right=getWidth()-dp(22,density);if(levels.length==0)return;float step=(right-left)/levels.length;selected=Math.max(0,Math.min(levels.length-1,(int)((x-left)/step)));moveLevel(y);}
        private void moveLevel(float y){if(selected<0||selected>=levels.length)return;float density=getResources().getDisplayMetrics().density,top=dp(28,density),bottom=getHeight()-dp(30,density);float fraction=Math.max(0,Math.min(1,(y-top)/Math.max(1,bottom-top)));levels[selected]=(short)(maxLevel-fraction*(maxLevel-minLevel));userChanged=true;if(audioEq!=null){try{audioEq.setBandLevel((short)selected,levels[selected]);}catch(Exception ignored){}}invalidate();}
        @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:selectBand(e.getX(),e.getY());return true;case MotionEvent.ACTION_MOVE:moveLevel(e.getY());return true;case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:selected=-1;performClick();return true;default:return true;}}
        @Override public boolean performClick(){super.performClick();return true;}
        private static float dp(float value,float density){return value*density;}
    }
}
