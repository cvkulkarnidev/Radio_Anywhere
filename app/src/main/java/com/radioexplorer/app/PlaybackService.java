package com.radioexplorer.app;
import android.app.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import java.util.concurrent.*;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.common.PlaybackException;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.datasource.DefaultHttpDataSource;

public final class PlaybackService extends Service {
    static final String PLAY="play",STOP="stop",SLEEP="sleep";
    static volatile String status="Nothing playing", title="", key=""; static volatile boolean active=false;
    static volatile double[] spectrum; static volatile int spectrumCenter; static volatile double signal=Double.NaN;
    private final Handler h=new Handler(Looper.getMainLooper()); private ExoPlayer player;private MediaSession session;private AudioManager manager;private AudioFocusRequest focus;private boolean hasFocus;
    private ExecutorService worker; private RtlClient rtl;private volatile AudioTrack audio;private volatile int generation;private boolean foreground;
    private final Runnable sleeper=()->stopAll("Sleep timer finished",true);
    private final BroadcastReceiver noisy=new BroadcastReceiver(){public void onReceive(Context c,Intent i){stopAll("Audio output disconnected",true);}};
    @Override public void onCreate(){super.onCreate();worker=Executors.newSingleThreadExecutor();manager=(AudioManager)getSystemService(AUDIO_SERVICE);NotificationManager nm=getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel("radio","Radio playback",NotificationManager.IMPORTANCE_LOW));
        session=new MediaSession(this,"RadioExplorer");session.setCallback(new MediaSession.Callback(){@Override public void onStop(){stopAll("Stopped",true);}@Override public void onPause(){stopAll("Paused — choose station to resume",true);}});session.setActive(true);
        AudioAttributes at=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(at).setOnAudioFocusChangeListener(x->{if(x==AudioManager.AUDIOFOCUS_LOSS||x==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT||x==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK)stopAll("Audio focus lost",true);},h).build();
        IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisy,f);
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent i,int flags,int id){if(i==null)return START_NOT_STICKY;String a=i.getAction();if(STOP.equals(a)){stopAll("Stopped",true);return START_NOT_STICKY;}if(SLEEP.equals(a)){h.removeCallbacks(sleeper);int m=i.getIntExtra("minutes",0);if(m>0&&active)h.postDelayed(sleeper,m*60_000L);if(!active)stopSelf();return START_NOT_STICKY;}
        if(!PLAY.equals(a)){stopSelf();return START_NOT_STICKY;}
        stopAll("Switching",false); title=i.getStringExtra("name");key=i.getStringExtra("id");if(title==null)title="Radio";active=true;status="Connecting…";foreground=true;startForeground(12,notification());
        if(manager.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){stopAll("Audio focus unavailable",true);return START_NOT_STICKY;}hasFocus=true;
        int hz=i.getIntExtra("hz",0);int g=generation;if(hz>0)playRf(i.getStringExtra("host"),i.getIntExtra("port",1234),hz,i.getIntExtra("deemphasis",50),g);else playUrl(i.getStringExtra("url"),g);return START_NOT_STICKY;
    }
    private Notification notification(){Intent open=new Intent(this,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(this,1,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,PlaybackService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE);return new Notification.Builder(this,"radio").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title).setContentText(status).setContentIntent(pi).setOngoing(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Stop",stop).build()).setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0)).build();}
    private void update(String s,boolean playing){status=s;session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,title).putString(MediaMetadata.METADATA_KEY_ARTIST,s).build());session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_STOP|PlaybackState.ACTION_PAUSE).setState(playing?PlaybackState.STATE_PLAYING:PlaybackState.STATE_BUFFERING,PlaybackState.PLAYBACK_POSITION_UNKNOWN,playing?1:0).build());if(foreground)getSystemService(NotificationManager.class).notify(12,notification());}
    private void playUrl(String url,int g){openStream(url,g,0);}
    @androidx.annotation.OptIn(markerClass=androidx.media3.common.util.UnstableApi.class)
    private void openStream(String url,int g,int retry){
        if(g!=generation||!active)return;
        if(!Directory.validUrl(url)){stopAll("Invalid stream URL",true);return;}
        try{
            if(player!=null){player.release();player=null;}
            DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory()
                .setUserAgent("RadioAnywhere/2.0 Android")
                .setConnectTimeoutMs(12000).setReadTimeoutMs(20000)
                .setAllowCrossProtocolRedirects(true);
            ExoPlayer exo=new ExoPlayer.Builder(this)
                .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(http)).build();
            player=exo;
            exo.setAudioAttributes(new androidx.media3.common.AudioAttributes.Builder()
                .setUsage(androidx.media3.common.C.USAGE_MEDIA)
                .setContentType(androidx.media3.common.C.AUDIO_CONTENT_TYPE_MUSIC).build(),false);
            exo.setWakeMode(androidx.media3.common.C.WAKE_MODE_LOCAL);
            exo.addListener(new Player.Listener(){
                @Override public void onIsPlayingChanged(boolean playing){
                    if(g!=generation||player!=exo)return;
                    if(playing)update("Playing live",true);
                }
                @Override public void onPlaybackStateChanged(int state){
                    if(g!=generation||player!=exo)return;
                    if(state==Player.STATE_BUFFERING)update("Buffering…",false);
                    if(state==Player.STATE_ENDED)retryStream(url,g,retry,"Stream ended");
                }
                @Override public void onPlayerError(PlaybackException e){
                    if(g==generation&&player==exo)retryStream(url,g,retry,e.getErrorCodeName());
                }
            });
            exo.setMediaItem(MediaItem.fromUri(url));exo.prepare();exo.play();
            h.postDelayed(()->{if(g==generation&&player==exo&&!exo.isPlaying())retryStream(url,g,retry,"Connection timed out");},40000);
        }catch(Exception e){retryStream(url,g,retry,e.getClass().getSimpleName());}
    }
    private void retryStream(String url,int g,int retry,String reason){
        if(g!=generation||!active)return;
        ExoPlayer old=player;player=null;if(old!=null)old.release();
        if(retry<1){update("Reconnecting…",false);h.postDelayed(()->openStream(url,g,retry+1),1500);}
        else stopAll("Stream unavailable · "+reason,true);
    }
    private void playRf(String host,int port,int hz,int deemphasis,int g){RtlClient client=new RtlClient();rtl=client;worker.execute(()->{AudioTrack track=null;try{client.connect(host,port);client.tune(hz-Dsp.OFFSET);client.settle();int size=AudioTrack.getMinBufferSize(Dsp.AUDIO_RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);if(size<=0)throw new IllegalStateException("Audio output unavailable");track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(Dsp.AUDIO_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(Math.max(size,8192)).setTransferMode(AudioTrack.MODE_STREAM).build();audio=track;track.play();h.post(()->{if(g==generation)update("Live RF · mono FM",true);});Dsp.Fm fm=new Dsp.Fm(deemphasis);byte[] b=new byte[32768];short[] pcm=new short[b.length/50+2];int frame=0;while(!Thread.currentThread().isInterrupted()){client.read(b);if(frame++%12==0){double[] p=Dsp.spectrum(b);if(g==generation){spectrum=p;spectrumCenter=hz-Dsp.OFFSET;signal=Dsp.channelScore(p,Dsp.OFFSET);}}int n=fm.process(b,b.length,pcm);if(track.write(pcm,0,n)<0)throw new IllegalStateException("AudioTrack write failed");}}catch(Exception e){h.post(()->{if(g==generation)stopAll("RF stopped: "+e.getMessage(),true);});}finally{client.close();if(track!=null){try{track.stop();}catch(Exception ignored){}track.release();}if(audio==track)audio=null;}});}
    private void stopAll(String reason,boolean finish){generation++;h.removeCallbacks(sleeper);if(player!=null){player.release();player=null;}if(rtl!=null){rtl.close();rtl=null;}if(hasFocus){manager.abandonAudioFocusRequest(focus);hasFocus=false;}active=false;status=reason;key="";spectrum=null;signal=Double.NaN;if(session!=null)session.setPlaybackState(new PlaybackState.Builder().setState(PlaybackState.STATE_STOPPED,0,0).build());if(finish){if(foreground)stopForeground(STOP_FOREGROUND_REMOVE);foreground=false;stopSelf();}}
    @Override public void onDestroy(){stopAll(status,false);unregisterReceiver(noisy);worker.shutdownNow();session.release();super.onDestroy();}
}
