package com.radioexplorer.app;

import java.util.Arrays;

/** Pure Java DSP for unsigned 8-bit interleaved I/Q. No Android dependency. */
public final class Dsp {
    public static final int RATE = 1_200_000, AUDIO_RATE = 48_000, FFT = 4096, OFFSET = 300_000;
    private Dsp() {}
    public static double[] spectrum(byte[] iq) {
        if (iq.length < FFT*2) throw new IllegalArgumentException("Need 4096 I/Q samples");
        double[] r = new double[FFT], q = new double[FFT];
        for(int n=0;n<FFT;n++) {
            double w = .5-.5*Math.cos(2*Math.PI*n/(FFT-1));
            r[n]=((iq[2*n]&255)-127.5)/128*w; q[n]=((iq[2*n+1]&255)-127.5)/128*w;
        }
        for(int i=1,j=0;i<FFT;i++) { int bit=FFT>>1; for(; (j&bit)!=0;bit>>=1) j^=bit; j^=bit;
            if(i<j){double x=r[i];r[i]=r[j];r[j]=x;x=q[i];q[i]=q[j];q[j]=x;} }
        for(int len=2;len<=FFT;len*=2){ double angle=-2*Math.PI/len, ca=Math.cos(angle),sa=Math.sin(angle);
            for(int i=0;i<FFT;i+=len){double a=1,b=0;for(int j=0;j<len/2;j++){
                int u=i+j,v=u+len/2; double x=r[v]*a-q[v]*b,y=r[v]*b+q[v]*a;
                r[v]=r[u]-x;q[v]=q[u]-y;r[u]+=x;q[u]+=y; double na=a*ca-b*sa;b=a*sa+b*ca;a=na;
            }} }
        double[] p=new double[FFT]; for(int i=0;i<FFT;i++){int j=(i+FFT/2)%FFT;p[i]=(r[j]*r[j]+q[j]*q[j])/(FFT*FFT*.375); } return p;
    }
    public static double db(double power){return 10*Math.log10(Math.max(1e-15,power));}
    /** Channel energy versus robust local spectral floor, in dB. Not calibrated RSSI. */
    public static double channelScore(double[] p, int offsetHz){
        if(p.length!=FFT || Math.abs(offsetHz)>430_000) throw new IllegalArgumentException("channel outside reliable passband");
        int center=FFT/2+(int)Math.round(offsetHz*(double)FFT/RATE), half=(int)(90_000.0*FFT/RATE);
        double total=0; for(int i=center-half;i<=center+half;i++) total+=p[i];
        double[] floor=new double[(int)(.8*FFT)]; int n=0;
        for(int i=FFT/10;i<FFT-FFT/10;i++) if(Math.abs(i-FFT/2)>35) floor[n++]=p[i];
        Arrays.sort(floor,0,n); double noise=floor[n/2]/Math.log(2); // exponential noise estimate
        return db(total/(2*half+1)/Math.max(1e-12,noise));
    }
    static double[] lowpass(int taps,double cutoff,double rate){
        double[] h=new double[taps];double sum=0;for(int i=0;i<taps;i++){int n=i-taps/2;double x=2*cutoff/rate;h[i]=(n==0?x:Math.sin(Math.PI*x*n)/(Math.PI*n))*(.42-.5*Math.cos(2*Math.PI*i/(taps-1))+.08*Math.cos(4*Math.PI*i/(taps-1)));sum+=h[i];}for(int i=0;i<taps;i++)h[i]/=sum;return h;
    }
    /** Offset tuning, complex lowpass/decimation, quadrature FM, audio LPF, 50/75 us de-emphasis. */
    public static final class Fm {
        private final double[] h=lowpass(81,95_000,RATE), a=lowpass(81,15_000,RATE/5.0);
        private final double[] ir=new double[h.length],qr=new double[h.length],ar=new double[a.length];
        private int pos,ap,phase,dec,adec; private double pi,pq,de; private boolean prev;
        private final double alpha;
        public Fm(int deemphasisUs){if(deemphasisUs!=50&&deemphasisUs!=75)throw new IllegalArgumentException("de-emphasis");alpha=1-Math.exp(-1.0/(AUDIO_RATE*deemphasisUs*1e-6));}
        public int process(byte[] iq,int len,short[] out){if(len<0||len>iq.length||(len&1)!=0||out.length<(len/50+1))throw new IllegalArgumentException("buffer size");int nout=0;
            for(int i=0;i<len;i+=2){double x=((iq[i]&255)-127.5)/128,y=((iq[i+1]&255)-127.5)/128;
                // Signal is +300k above tuner center; multiply by exp(-j*pi*n/2).
                double u,v;switch(phase++&3){case 0:u=x;v=y;break;case 1:u=y;v=-x;break;case 2:u=-x;v=-y;break;default:u=-y;v=x;}
                ir[pos]=u;qr[pos]=v;pos=(pos+1)%h.length;if(++dec!=5)continue;dec=0;
                double re=0,im=0;int k=pos;for(double c:h){if(--k<0)k=h.length-1;re+=c*ir[k];im+=c*qr[k];}
                double fm=prev?Math.atan2(im*pi-re*pq,re*pi+im*pq)*(RATE/5.0)/(2*Math.PI*75_000):0;pi=re;pq=im;prev=true;
                ar[ap]=fm;ap=(ap+1)%a.length;if(++adec!=5)continue;adec=0;double z=0;k=ap;for(double c:a){if(--k<0)k=a.length-1;z+=c*ar[k];}
                de+=alpha*(z-de);out[nout++]=(short)Math.round(Math.max(-1,Math.min(1,de*1.7))*32767);
            }return nout;
        }
    }
}
