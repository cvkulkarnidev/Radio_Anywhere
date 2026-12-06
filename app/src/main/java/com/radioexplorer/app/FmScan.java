package com.radioexplorer.app;
import java.util.*;
import java.io.*;
import java.util.function.BooleanSupplier;

/** 206 frequency grid points, spectrum averaging and local peak selection. */
public final class FmScan {
    public static final int FIRST=87_500_000,LAST=108_000_000,STEP=100_000,COUNT=(LAST-FIRST)/STEP+1;
    public interface Receiver {void tune(int hz)throws IOException;void settle()throws IOException;void read(byte[] data)throws IOException;}
    public interface Progress {void update(int done,int center,double[] spectrum);}
    public static final class Hit {public final int hz;public final double score;Hit(int hz,double score){this.hz=hz;this.score=score;}}
    public static List<Hit> scan(Receiver r,double minimum,BooleanSupplier cancelled,Progress progress)throws IOException{
        if(!Double.isFinite(minimum)||minimum<3||minimum>50)throw new IllegalArgumentException("threshold");ArrayList<Hit> all=new ArrayList<>();byte[] b=new byte[Dsp.FFT*2];
        for(int base=FIRST;base<=LAST;base+=3*STEP){if(cancelled.getAsBoolean())return Collections.emptyList();int center=base-150_000;r.tune(center);r.settle();double[] avg=new double[Dsp.FFT];for(int k=0;k<5;k++){r.read(b);double[] p=Dsp.spectrum(b);for(int j=0;j<p.length;j++)avg[j]+=p[j]/5;}
            if(cancelled.getAsBoolean())return Collections.emptyList();for(int j=0;j<3&&base+j*STEP<=LAST;j++){int f=base+j*STEP;all.add(new Hit(f,Dsp.channelScore(avg,f-center)));}progress.update(all.size(),center,avg);}
        ArrayList<Hit> hits=new ArrayList<>();for(int i=0;i<all.size();i++){Hit x=all.get(i);if(x.score>=minimum&&(i==0||x.score>all.get(i-1).score)&&(i==all.size()-1||x.score>=all.get(i+1).score))hits.add(x);}return hits;
    }
}
