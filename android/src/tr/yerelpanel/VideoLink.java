package tr.yerelpanel;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

final class VideoLink {
    static boolean accepts(String value, boolean stream) {
        if (value.isEmpty() || value.length() > 2048) return false;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch < 33 || ch > 126 || ch == '\\') return false;
        }
        URI uri;
        try { uri = new URI(value); }
        catch (URISyntaxException invalid) { return false; }
        if (uri.getHost() == null || uri.getUserInfo() != null ||
                uri.getPort() == 0 || uri.getPort() > 65535) return false;
        if ("https".equalsIgnoreCase(uri.getScheme())) return true;
        if (!stream || !"http".equalsIgnoreCase(uri.getScheme())) return false;
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.matches("(?:[a-z0-9](?:[a-z0-9-]*[a-z0-9])?\\.)+local\\.?")) return true;
        if (!host.matches("(?:0|[1-9][0-9]{0,2})(?:\\.(?:0|[1-9][0-9]{0,2})){3}")) return false;
        String[] octets = host.split("\\.");
        for (String part : octets) if (Integer.parseInt(part) > 255) return false;
        int first = Integer.parseInt(octets[0]), second = Integer.parseInt(octets[1]);
        return first == 10 || (first == 172 && second >= 16 && second <= 31) ||
                (first == 192 && second == 168);
    }
}
