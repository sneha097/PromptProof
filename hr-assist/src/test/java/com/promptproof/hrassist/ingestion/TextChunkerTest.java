package com.promptproof.hrassist.ingestion;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TextChunkerTest {

    private static TextChunker chunker(int maxChars, int overlapChars) {
        return new TextChunker(new ChunkingProperties(maxChars, overlapChars));
    }

    @Test
    void nullOrBlankText_returnsNoChunks() {
        TextChunker chunker = chunker(100, 20);
        assertThat(chunker.chunk(null)).isEmpty();
        assertThat(chunker.chunk("   \n\n  ")).isEmpty();
    }

    @Test
    void shortText_returnsSingleTrimmedChunk() {
        assertThat(chunker(100, 20).chunk("  Employees receive 24 days.  "))
                .containsExactly("Employees receive 24 days.");
    }

    @Test
    void noChunkEverExceedsMaxChars() {
        String text = IntStream.range(0, 40)
                .mapToObj(i -> "Paragraph " + i + " " + "word ".repeat(i % 7 * 5))
                .collect(Collectors.joining("\n\n"));

        List<String> chunks = chunker(150, 30).chunk(text);

        assertThat(chunks).isNotEmpty()
                .allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(150));
    }

    @Test
    void consecutiveChunksShareOverlap() {
        String text = IntStream.range(0, 6)
                .mapToObj(i -> "Paragraph " + i + " " + "word ".repeat(10).strip())
                .collect(Collectors.joining("\n\n"));

        List<String> chunks = chunker(150, 20).chunk(text);

        assertThat(chunks).hasSizeGreaterThan(1);
        String overlap = chunks.get(1).substring(0, chunks.get(1).indexOf("\n\n"));
        assertThat(overlap).isNotBlank();
        assertThat(chunks.get(0)).endsWith(overlap);
    }

    @Test
    void longParagraph_isSplitBySentences_andLosesNoContent() {
        String paragraph = IntStream.range(0, 30)
                .mapToObj(i -> "Sentence number " + i + " is here.")
                .collect(Collectors.joining(" "));

        List<String> chunks = chunker(200, 40).chunk(paragraph);

        assertThat(chunks).hasSizeGreaterThan(1)
                .allSatisfy(chunk -> assertThat(chunk.length()).isLessThanOrEqualTo(200));
        String all = String.join(" ", chunks);
        IntStream.range(0, 30)
                .forEach(i -> assertThat(all).contains("Sentence number " + i + " is here."));
    }

    @Test
    void windowsLineEndings_areTreatedAsParagraphBreaks() {
        assertThat(chunker(30, 0).chunk("First para.\r\n\r\nSecond para."))
                .containsExactly("First para.\n\nSecond para.");
    }

    @Test
    void invalidConfiguration_failsFast() {
        assertThatThrownBy(() -> chunker(100, 98)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> chunker(100, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void estimateTokens_isRoughlyFourCharactersPerToken() {
        assertThat(TextChunker.estimateTokens("")).isZero();
        assertThat(TextChunker.estimateTokens("abcd")).isEqualTo(1);
        assertThat(TextChunker.estimateTokens("abcde")).isEqualTo(2);
    }
}