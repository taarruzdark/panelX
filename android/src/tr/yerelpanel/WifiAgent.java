package tr.yerelpanel;

import android.content.Context;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URL;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;

final class WifiAgent {
    private static final String SERVICE_TYPE = "_yerelpanel._tcp.";
    private static final Object DISCOVERY_LOCK = new Object();
    private final NsdManager manager;

    WifiAgent(Context context) {
        manager = (NsdManager) context.getSystemService(Context.NSD_SERVICE);
    }

    InetSocketAddress locate(String id, int pairedPort) throws Exception {
        if (!id.matches("[a-f0-9]{32}")) throw new IOException("Invalid agent identity");
        try {
            synchronized (DISCOVERY_LOCK) {
                return discover(id);
            }
        } catch (InterruptedException interrupted) {
            throw interrupted;
        } catch (Exception discoveryFailure) {
            if (pairedPort < 1 || pairedPort > 65535) throw discoveryFailure;
            InetAddress address = InetAddress.getByName("yp-" + id + ".local");
            return new InetSocketAddress(address, pairedPort);
        }
    }

    private InetSocketAddress discover(String id) throws Exception {
        if (manager == null || !id.matches("[a-f0-9]{32}")) throw new IOException("Discovery unavailable");
        String name = "YerelPanel-" + id;
        CompletableFuture<InetSocketAddress> result = new CompletableFuture<>();
        AtomicBoolean resolving = new AtomicBoolean();
        NsdManager.DiscoveryListener discovery = new NsdManager.DiscoveryListener() {
            @Override public void onDiscoveryStarted(String type) {}
            @Override public void onDiscoveryStopped(String type) {}
            @Override public void onServiceLost(NsdServiceInfo info) {}
            @Override public void onStartDiscoveryFailed(String service, int error) {
                result.completeExceptionally(new IOException("Discovery failed: " + error));
            }
            @Override public void onStopDiscoveryFailed(String service, int error) {}
            @Override public void onServiceFound(NsdServiceInfo info) {
                String found = info.getServiceName();
                if (!(found.equals(name) || found.startsWith(name + " (")) ||
                        result.isDone() || !resolving.compareAndSet(false, true)) return;
                try {
                    manager.resolveService(info, new NsdManager.ResolveListener() {
                        @Override public void onResolveFailed(NsdServiceInfo ignored, int error) {
                            result.completeExceptionally(new IOException("Resolution failed: " + error));
                        }
                        @Override public void onServiceResolved(NsdServiceInfo resolved) {
                            InetAddress address = resolved.getHost();
                            if (address == null || resolved.getPort() <= 0) {
                                result.completeExceptionally(new IOException("Missing endpoint"));
                            } else {
                                result.complete(new InetSocketAddress(address, resolved.getPort()));
                            }
                        }
                    });
                } catch (RuntimeException failure) {
                    result.completeExceptionally(failure);
                }
            }
        };
        manager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discovery);
        try {
            return result.get(5, TimeUnit.SECONDS);
        } finally {
            result.cancel(false);
            try {
                manager.stopServiceDiscovery(discovery);
            } catch (IllegalArgumentException alreadyStopped) {
                // Android removes the listener when discovery startup fails.
            }
        }
    }

    static HttpsURLConnection connect(InetSocketAddress endpoint, String path, String pin) throws Exception {
        if (!pin.matches("[a-f0-9]{64}")) throw new CertificateException("Missing certificate pin");
        byte[] expected = new byte[32];
        for (int i = 0; i < expected.length; i++) {
            expected[i] = (byte) Integer.parseInt(pin.substring(i * 2, i * 2 + 2), 16);
        }
        TrustManager pinned = new X509TrustManager() {
            @Override public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
            @Override public void checkClientTrusted(X509Certificate[] chain, String type)
                    throws CertificateException {
                throw new CertificateException("Unexpected client certificate");
            }
            @Override public void checkServerTrusted(X509Certificate[] chain, String type)
                    throws CertificateException {
                if (chain == null || chain.length == 0) throw new CertificateException("Empty chain");
                chain[0].checkValidity();
                try {
                    byte[] fingerprint = MessageDigest.getInstance("SHA-256").digest(chain[0].getEncoded());
                    if (!MessageDigest.isEqual(expected, fingerprint)) {
                        throw new CertificateException("Certificate pin mismatch");
                    }
                } catch (java.security.NoSuchAlgorithmException unavailable) {
                    throw new CertificateException(unavailable);
                }
            }
        };
        SSLContext tls = SSLContext.getInstance("TLS");
        tls.init(null, new TrustManager[]{pinned}, null);
        URL url = new URL("https", endpoint.getAddress().getHostAddress(), endpoint.getPort(), path);
        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection(java.net.Proxy.NO_PROXY);
        connection.setSSLSocketFactory(tls.getSocketFactory());
        // The USB-paired certificate is the identity, and its DHCP address can change.
        connection.setHostnameVerifier((host, session) -> {
            try {
                byte[] fingerprint = MessageDigest.getInstance("SHA-256")
                        .digest(session.getPeerCertificates()[0].getEncoded());
                return MessageDigest.isEqual(expected, fingerprint);
            } catch (java.security.GeneralSecurityException | IOException invalid) {
                return false;
            }
        });
        return connection;
    }
}
