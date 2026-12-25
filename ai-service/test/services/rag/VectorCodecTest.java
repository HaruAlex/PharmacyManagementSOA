package services.rag;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class VectorCodecTest {
    @Test
    void roundTripsFloatVectorAndComputesCosineSimilarity() {
        float[] a = {1.0f, 0.5f, -0.25f, 2.0f};
        byte[] encoded = VectorCodec.encode(a);
        float[] decoded = VectorCodec.decode(encoded);

        assertThat(decoded).containsExactly(a);
        assertThat(VectorCodec.cosineSimilarity(a, decoded)).isCloseTo(1.0, within(1e-6));
        assertThat(VectorCodec.cosineSimilarity(new float[]{1f, 0f}, new float[]{0f, 1f})).isCloseTo(0.0, within(1e-6));
        assertThat(VectorCodec.cosineSimilarity(new float[]{1f, 0f}, new float[]{1f, 0f, 0f})).isEqualTo(0.0);
    }
}
