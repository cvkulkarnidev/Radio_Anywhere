package com.radioexplorer.app;
import java.io.*;
import java.net.*;
import java.util.*;

/** Standard RTL0 header, unsigned 8-bit I/Q and big-endian rtl_tcp commands. */
public final class RtlClient implements Closeable, FmScan.Receiver {
    private final Socket socket = new Socket(); private DataInputStream in; private DataOutputStream out;
    public void connect(String host,int port) throws IOException {
        try { socket.connect(new InetSocketAddress(host,port),3500);socket.setSoTimeout(4000);socket.setTcpNoDelay(true);
            in=new DataInputStream(new BufferedInputStream(socket.getInputStream(),65536));out=new DataOutputStream(socket.getOutputStream());
            byte[] magic=new byte[4];in.readFully(magic);if(!Arrays.equals(magic,new byte[]{'R','T','L','0'}))throw new IOException("Not a standard RTL0 rtl_tcp server");in.readInt();in.readInt();
            command(2,Dsp.RATE);command(3,0);
        }catch(IOException e){close();throw e;}
    }
    public void command(int cmd,int value)throws IOException{out.writeByte(cmd);out.writeInt(value);out.flush();}
    public void tune(int hz)throws IOException{command(1,hz);}
    public void read(byte[] b)throws IOException{in.readFully(b);}
    public void settle()throws IOException{byte[] b=new byte[32768];for(int i=0;i<36;i++)read(b);}
    public void close(){try{socket.close();}catch(IOException ignored){}}
}
