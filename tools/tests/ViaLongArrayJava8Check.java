import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.LongArrayType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.CompositeByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.ByteOrder;
import java.util.Arrays;

/** Exercises the codec that previously failed during Types initialization on Java 8. */
public final class ViaLongArrayJava8Check {
    public static void main(String[] args) {
        if (Types.LONG_ARRAY_PRIMITIVE == null) throw new AssertionError("Types initialization failed");
        for (int length : new int[]{0, 1, 31, 32, 33, 1024}) {
            check(Unpooled.buffer(8), length);
            check(Unpooled.directBuffer(8), length);
            check(Unpooled.buffer(8).order(ByteOrder.LITTLE_ENDIAN), length);
            CompositeByteBuf composite = Unpooled.compositeBuffer();
            composite.addComponents(Unpooled.buffer(16).writeZero(16),
                    Unpooled.buffer(Math.max(16, length * 8)).writeZero(Math.max(16, length * 8)));
            composite.clear();
            check(composite, length);
        }
        ByteBuf wrongLength = Unpooled.buffer();
        try {
            try {
                new LongArrayType(2).write(wrongLength, new long[]{1L});
                throw new AssertionError("Fixed-length mismatch was accepted");
            } catch (IllegalArgumentException expected) { }
        } finally {
            wrongLength.release();
        }
        System.out.println("ViaLongArrayJava8Check: Types initialized; all codec checks passed");
    }

    private static void check(ByteBuf actual, int length) {
        ByteBuf expected = Unpooled.buffer().order(actual.order());
        try {
            long[] values = new long[length];
            for (int i = 0; i < length; i++) values[i] = Long.rotateLeft(0x8040201008040201L, i);
            actual.writeByte(0x5A);
            expected.writeByte(0x5A);
            actual.readerIndex(1);
            LongArrayType.writeFixedLength(actual, values);
            for (long value : values) expected.writeLong(value);
            if (actual.readerIndex() != 1 || actual.writerIndex() != expected.writerIndex()) {
                throw new AssertionError("Buffer indices changed incorrectly for " + length);
            }
            for (int i = 0; i < expected.writerIndex(); i++) {
                if (actual.getByte(i) != expected.getByte(i)) {
                    throw new AssertionError("Wire bytes differ at " + i + " for " + length);
                }
            }
            if (!Arrays.equals(values, LongArrayType.readFixedLength(actual, length))) {
                throw new AssertionError("Fixed-length round trip failed");
            }
            actual.clear();
            Types.LONG_ARRAY_PRIMITIVE.write(actual, values);
            if (!Arrays.equals(values, Types.LONG_ARRAY_PRIMITIVE.read(actual)) || actual.isReadable()) {
                throw new AssertionError("Variable-length round trip failed");
            }
        } finally {
            actual.release();
            expected.release();
        }
    }
}
