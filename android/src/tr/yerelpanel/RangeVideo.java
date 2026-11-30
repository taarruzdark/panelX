package tr.yerelpanel;

import android.media.MediaDataSource;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class RangeVideo extends MediaDataSource {
    interface Connection {
        HttpURLConnection open() throws Exception;
    }

    private static final int BLOCK = 512 * 1024;
    private static final Pattern RANGE = Pattern.compile("bytes ([0-9]+)-([0-9]+)/([0-9]+)");
    private final Connection connection;
    private final String token;
    private final byte[] cache = new byte[BLOCK];
    private long offset = -1;
    private int length;
    private long size = -1;
    private volatile boolean closed;

    RangeVideo(Connection connection, String token) {
        this.connection = connection;
        this.token = token;
    }

    @Override public synchronized long getSize() throws IOException {
        if (size < 0) fetch(0);
        return size;
    }

    @Override public synchronized int readAt(long position, byte[] result, int start, int count)
            throws IOException {
        if (closed) throw new IOException("Video closed");
        if (position < 0) throw new IOException("Invalid position");
        if (count == 0) return 0;
        if (position >= getSize()) return -1;
        if (offset < 0 || position < offset || position - offset >= length) {
            fetch(position / BLOCK * BLOCK);
        }
        int index = (int) (position - offset);
        int available = Math.min(count, length - index);
        System.arraycopy(cache, index, result, start, available);
        return available;
    }

    private void fetch(long start) throws IOException {
        if (closed) throw new IOException("Video closed");
        HttpURLConnection http = null;
        try {
            http = connection.open();
            http.setConnectTimeout(3500);
            http.setReadTimeout(8000);
            http.setInstanceFollowRedirects(false);
            http.setRequestProperty("Authorization", "Bearer " + token);
            http.setRequestProperty("Accept-Encoding", "identity");
            http.setRequestProperty("Range", "bytes=" + start + "-" + (start + BLOCK - 1));
            if (http.getResponseCode() != 206) throw new IOException("Range unavailable");
            String header = http.getHeaderField("Content-Range");
            Matcher match = RANGE.matcher(header == null ? "" : header);
            if (!match.matches()) throw new IOException("Invalid Content-Range");
            long first = Long.parseLong(match.group(1));
            long end = Long.parseLong(match.group(2));
            long total = Long.parseLong(match.group(3));
            if (first != start || end < start || end - start >= BLOCK || end >= total ||
                    (size >= 0 && total != size) || end != Math.min(total - 1, start + BLOCK - 1)) throw new IOException("Unexpected video range");
            int bytes = (int) (end - start + 1);
            offset = -1;
            try (DataInputStream input = new DataInputStream(http.getInputStream())) {
                input.readFully(cache, 0, bytes);
            }
            size = total;
            length = bytes;
            offset = start;
        } catch (Exception failure) {
            if (failure instanceof IOException) throw (IOException) failure;
            throw new IOException("Video connection failed", failure);
        } finally {
            if (http != null) http.disconnect();
        }
    }

    @Override public void close() { closed = true; }
}
