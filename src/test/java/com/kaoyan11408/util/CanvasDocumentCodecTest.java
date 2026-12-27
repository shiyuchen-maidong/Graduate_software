package com.kaoyan11408.util;

import com.kaoyan11408.model.CanvasDocument;
import com.kaoyan11408.model.CanvasImageBlock;
import com.kaoyan11408.model.CanvasTextBlock;
import com.kaoyan11408.model.InkPoint;
import com.kaoyan11408.model.InkStroke;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CanvasDocumentCodecTest {
    @Test
    void freeformCanvasRoundTripsTextImagesOrderAndInk() {
        CanvasDocument document = new CanvasDocument(
                List.of(new CanvasTextBlock(1L, 0.1, 0.2, 0.4, 0.18, 3, "极限与连续\n第二行")),
                List.of(new CanvasImageBlock(2L, 0, 0.3, 0.4, 0.32, 0.2, 1)),
                List.of(new InkStroke("#2f6a64", 2.6, List.of(
                        new InkPoint(0.2, 0.3), new InkPoint(0.6, 0.7)))));

        String encoded = CanvasDocumentCodec.encode(document);
        assertThat(encoded).isNotBlank();
        CanvasDocument decoded = CanvasDocumentCodec.decode(encoded);
        assertThat(decoded).isEqualTo(document);
        assertThat(CanvasDocumentCodec.encode(CanvasDocument.empty())).isEmpty();
        assertThat(CanvasDocumentCodec.decode("")).isEqualTo(CanvasDocument.empty());
        assertThat(CanvasDocumentCodec.decode("bad data")).isEqualTo(CanvasDocument.empty());
    }
}
