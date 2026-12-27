package com.kaoyan11408.util;

import com.kaoyan11408.model.InkPoint;
import com.kaoyan11408.model.InkStroke;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class InkDataCodecTest {
    @Test
    void handwritingStrokesRoundTrip() {
        List<InkStroke> strokes = List.of(
                new InkStroke("#245a65", 2.6, List.of(
                        new InkPoint(0.1, 0.2), new InkPoint(0.5, 0.6))),
                new InkStroke("#8b3b32", 4.2, List.of(new InkPoint(0.9, 0.8))));

        String encoded = InkDataCodec.encode(strokes);
        assertThat(encoded).isNotBlank();
        assertThat(InkDataCodec.decode(encoded)).isEqualTo(strokes);
        assertThat(InkDataCodec.encode(List.of())).isEmpty();
        assertThat(InkDataCodec.decode("bad data")).isEmpty();
        assertThat(InkDataCodec.decode("")).isEmpty();
    }
}
