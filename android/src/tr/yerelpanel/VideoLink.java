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

    private static final String ID = "[A-Za-z0-9_-]{6,64}";

    /**
     * The embedded-player address for a YouTube video, playlist, Short or live link, or null for other addresses.
     * Playlists play through in order; a video opened from a playlist keeps the rest of the list after it.
     */
    static String youtubeEmbed(String value) {
        URI uri;
        try { uri = new URI(value); }
        catch (URISyntaxException invalid) { return null; }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (host.startsWith("www.") || host.startsWith("m.")) host = host.substring(host.indexOf('.') + 1);
        if (host.startsWith("music.")) host = host.substring(6);
        String path = uri.getPath() == null ? "" : uri.getPath();
        String video = null, list = null;
        String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            String key = pair.substring(0, eq), val = pair.substring(eq + 1);
            if ("v".equals(key)) video = val;
            else if ("list".equals(key)) list = val;
        }
        if ("youtu.be".equals(host)) {
            video = path.replaceFirst("^/", "");
        } else if ("youtube.com".equals(host) || "youtube-nocookie.com".equals(host)) {
            for (String prefix : new String[]{"/shorts/", "/live/", "/embed/"}) {
                if (path.startsWith(prefix)) video = path.substring(prefix.length()).replaceFirst("/.*", "");
            }
            if ("/embed/videoseries".equals(path)) video = null;
        } else {
            return null;
        }
        boolean hasVideo = video != null && video.matches(ID), hasList = list != null && list.matches(ID);
        if (!hasVideo && !hasList) return null;
        StringBuilder embed = new StringBuilder("https://www.youtube-nocookie.com/embed/")
                .append(hasVideo ? video : "videoseries").append("?autoplay=1&playsinline=1&rel=0&modestbranding=1");
        if (hasList) embed.append("&list=").append(list);
        return embed.toString();
    }
}
