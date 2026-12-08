package id.kasir.toko;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(BtLinkPlugin.class);
        super.onCreate(savedInstanceState);
        // Izinkan suara web diputar tanpa sentuhan (layar pelanggan tidak disentuh)
        getBridge().getWebView().getSettings().setMediaPlaybackRequiresUserGesture(false);
    }
}
