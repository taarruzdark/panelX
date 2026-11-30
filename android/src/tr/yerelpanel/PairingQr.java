package tr.yerelpanel;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

final class PairingQr {
    static String read(byte[] frame, int width, int height) {
        int side = Math.min(width, height);
        if (side <= 0 || (long) width * height > frame.length) return null;
        PlanarYUVLuminanceSource crop = new PlanarYUVLuminanceSource(frame, width, height,
                (width - side) / 2, (height - side) / 2, side, side, false);
        try {
            String text = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(crop))).getText();
            PairingKey key = PairingKey.parse(text);
            return key != null && key.isWireless() ? text : null;
        } catch (ReaderException unreadable) {
            return null;
        }
    }
}
