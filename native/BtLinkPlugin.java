package id.kasir.toko;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.*;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Build;
import android.view.Window;
import android.view.WindowManager;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import com.getcapacitor.*;
import com.getcapacitor.annotation.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.*;

@SuppressLint("MissingPermission")
@CapacitorPlugin(name = "BtLink", permissions = { @Permission(alias = "bt", strings = { Manifest.permission.BLUETOOTH_CONNECT }) })
public class BtLinkPlugin extends Plugin {
    private static final UUID ID = UUID.fromString("7b1e6c52-3d4a-4f0e-9a51-2c8f6d0b9e14");
    private final ExecutorService writer = Executors.newSingleThreadExecutor();
    private volatile BluetoothServerSocket server;
    private volatile BluetoothSocket socket;
    private volatile int session = 0;

    private BluetoothAdapter adapter() { return getContext().getSystemService(BluetoothManager.class).getAdapter(); }

    @PluginMethod public void init(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 31 && getPermissionState("bt") != PermissionState.GRANTED) requestPermissionForAlias("bt", call, "done");
        else done(call);
    }

    @PermissionCallback private void done(PluginCall call) {
        if (Build.VERSION.SDK_INT >= 31 && getPermissionState("bt") != PermissionState.GRANTED) { call.reject("Izin Bluetooth ditolak"); return; }
        if (adapter() == null || !adapter().isEnabled()) { call.reject("Nyalakan Bluetooth dulu"); return; }
        JSArray list = new JSArray();
        for (BluetoothDevice d : adapter().getBondedDevices()) list.put(new JSObject().put("name", d.getName()).put("address", d.getAddress()));
        call.resolve(new JSObject().put("devices", list));
    }

    @PluginMethod public void listen(PluginCall call) {
        close();
        final int me = session;
        fullscreen(true);
        try { server = adapter().listenUsingRfcommWithServiceRecord("KasirDisplay", ID); }
        catch (Exception e) { call.reject(e.getMessage()); return; }
        final BluetoothServerSocket s = server;
        new Thread(() -> {
            while (me == session) {
                try { socket = s.accept(); read(socket); } catch (Exception e) { break; }
            }
        }).start();
        call.resolve();
    }

    @PluginMethod public void connect(PluginCall call) {
        close();
        new Thread(() -> {
            try {
                BluetoothSocket s = adapter().getRemoteDevice(call.getString("address")).createRfcommSocketToServiceRecord(ID);
                socket = s;
                s.connect();
                call.resolve();
                read(s);
            } catch (Exception e) { call.reject("Gagal terhubung: " + e.getMessage()); }
        }).start();
    }

    private void read(BluetoothSocket s) {
        state(true);
        try (BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) notifyListeners("msg", new JSObject().put("data", line));
        } catch (IOException ignored) {}
        try { s.close(); } catch (IOException ignored) {}
        if (socket == s) state(false);
    }

    private void state(boolean on) { notifyListeners("state", new JSObject().put("connected", on)); }

    @PluginMethod public void send(PluginCall call) {
        final BluetoothSocket s = socket;
        final String data = call.getString("data", "") + "\n";
        writer.execute(() -> {
            try { s.getOutputStream().write(data.getBytes(StandardCharsets.UTF_8)); call.resolve(); }
            catch (Exception e) { call.reject("Tidak terhubung"); }
        });
    }


    // Nada "ding-ding-ding" pembayaran berhasil, dibuat native supaya tetap bunyi
    // walau layar pelanggan tidak pernah disentuh (WebView memblokir audio tanpa interaksi).
    @PluginMethod public void chime(PluginCall call) {
        new Thread(() -> {
            AudioTrack t = null;
            try {
                final int rate = 44100;
                final double[][] notes = { { 880.0, 0.00 }, { 1318.5, 0.16 }, { 1760.0, 0.32 } };
                final int n = (int) (rate * 0.95);
                short[] pcm = new short[n];
                for (double[] note : notes) {
                    int start = (int) (note[1] * rate), len = (int) (rate * 0.5);
                    for (int i = 0; i < len && start + i < n; i++) {
                        double e = Math.min(1.0, i / (rate * 0.01)) * Math.exp(-5.0 * i / len);
                        int v = pcm[start + i] + (int) (Math.sin(2 * Math.PI * note[0] * i / rate) * e * 9000);
                        pcm[start + i] = (short) Math.max(-32768, Math.min(32767, v));
                    }
                }
                t = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                    .setAudioFormat(new AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(pcm.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC).build();
                t.write(pcm, 0, pcm.length);
                t.play();
                call.resolve();
                Thread.sleep(1100);
            } catch (Exception e) {
                call.reject("Suara gagal: " + e.getMessage());
            } finally {
                if (t != null) t.release();
            }
        }).start();
    }

    @PluginMethod public void stop(PluginCall call) {
        close();
        fullscreen(false);
        call.resolve();
    }

    private void fullscreen(boolean on) {
        getActivity().runOnUiThread(() -> {
            Window w = getActivity().getWindow();
            WindowInsetsControllerCompat c = WindowCompat.getInsetsController(w, w.getDecorView());
            if (on) {
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsetsCompat.Type.systemBars());
            } else {
                w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                c.show(WindowInsetsCompat.Type.systemBars());
            }
        });
    }

    private void close() {
        session++;
        try { if (server != null) server.close(); } catch (IOException ignored) {}
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        server = null;
        socket = null;
    }
}
