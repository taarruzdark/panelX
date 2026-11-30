package tr.yerelpanel;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class PairingKey {
    private static final Pattern WIRELESS = Pattern.compile(
            "yp1\\.([a-f0-9]{32})\\.([0-9]{1,5})\\.([a-f0-9]{64})\\.([A-Za-z0-9_-]{24})");

    final String agentId;
    final int port;
    final String pin;
    final String code;

    private PairingKey(String agentId, int port, String pin, String code) {
        this.agentId = agentId;
        this.port = port;
        this.pin = pin;
        this.code = code;
    }

    static PairingKey parse(String value) {
        if (value.matches("[0-9]{8}")) return new PairingKey(null, 0, null, value);
        Matcher match = WIRELESS.matcher(value);
        if (!match.matches()) return null;
        int port = Integer.parseInt(match.group(2));
        if (port < 1 || port > 65535) return null;
        return new PairingKey(match.group(1), port, match.group(3), match.group(4));
    }

    boolean isWireless() { return agentId != null; }
}
