package dev.wtfpolar.utils.network;

import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

public final class PacketInflation {
    private PacketInflation() {}

    public static int inflateFully(Inflater inflater, ByteBuffer output) throws DataFormatException {
        int total = 0;
        while (output.hasRemaining()) {
            int read = inflater.inflate(output);
            total += read;
            if (inflater.finished() || read == 0) break;
        }
        return total;
    }
}
