package com.promptproof.hrassist.ingestion;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Splits text into chunks of at most {@code maxChars} characters.
 * Strategy: split on paragraphs, split over-long paragraphs on sentences
 * (and hard-split as a last resort), then pack pieces into chunks with
 * a word-aligned overlap carried from the previous chunk.
 */
@Component
public class TextChunker {

    private static final String PARAGRAPH_SEPARATOR = "\n\n";
    private static final Pattern PARAGRAPH_BREAK = Pattern.compile("\\n\\s*\\n");
    private static final Pattern SENTENCE_BREAK = Pattern.compile("(?<=[.!?])\\s+");

    private final int maxChars;
    private final int overlapChars;
    private final int pieceLimit;

    public TextChunker(ChunkingProperties properties) {
        this.maxChars = properties.maxChars();
        this.overlapChars = properties.overlapChars();
        if (overlapChars < 0) {
            throw new IllegalArgumentException("hrassist.chunking.overlap-chars must be >= 0");
        }
        // A piece must still fit after an overlap and a separator are prepended.
        this.pieceLimit = maxChars - overlapChars - PARAGRAPH_SEPARATOR.length();
        if (pieceLimit <= 0) {
            throw new IllegalArgumentException(
                    "hrassist.chunking.max-chars must be greater than overlap-chars + 2");
        }
    }

    /** Rough token estimate: ~4 characters per token for English text. */
    public static int estimateTokens(String text) {
        return (text.length() + 3) / 4;
    }

    /** Normalises line endings to \n and trims surrounding whitespace. */
    public static String normalize(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n').strip();
    }

    public List<String> chunk(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> pieces = new ArrayList<>();
        for (String paragraph : PARAGRAPH_BREAK.split(normalize(text))) {
            String p = paragraph.strip();
            if (p.isEmpty()) {
                continue;
            }
            if (p.length() <= pieceLimit) {
                pieces.add(p);
            } else {
                pieces.addAll(splitLongParagraph(p));
            }
        }
        return pack(pieces);
    }

    private List<String> pack(List<String> pieces) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String piece : pieces) {
            boolean wouldOverflow = !current.isEmpty()
                    && current.length() + PARAGRAPH_SEPARATOR.length() + piece.length() > maxChars;
            if (wouldOverflow) {
                String finished = current.toString();
                chunks.add(finished);
                current = new StringBuilder(overlapTail(finished));
            }
            if (!current.isEmpty()) {
                current.append(PARAGRAPH_SEPARATOR);
            }
            current.append(piece);
        }
        if (!current.isEmpty()) {
            chunks.add(current.toString());
        }
        return chunks;
    }

    private List<String> splitLongParagraph(String paragraph) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String sentence : SENTENCE_BREAK.split(paragraph)) {
            if (sentence.length() > pieceLimit) {
                if (!current.isEmpty()) {
                    parts.add(current.toString());
                    current.setLength(0);
                }
                parts.addAll(hardSplit(sentence));
                continue;
            }
            if (!current.isEmpty() && current.length() + 1 + sentence.length() > pieceLimit) {
                parts.add(current.toString());
                current.setLength(0);
            }
            if (!current.isEmpty()) {
                current.append(' ');
            }
            current.append(sentence);
        }
        if (!current.isEmpty()) {
            parts.add(current.toString());
        }
        return parts;
    }

    private List<String> hardSplit(String text) {
        List<String> parts = new ArrayList<>();
        for (int start = 0; start < text.length(); start += pieceLimit) {
            String part = text.substring(start, Math.min(text.length(), start + pieceLimit)).strip();
            if (!part.isEmpty()) {
                parts.add(part);
            }
        }
        return parts;
    }

    private String overlapTail(String chunk) {
        if (overlapChars == 0) {
            return "";
        }
        if (chunk.length() <= overlapChars) {
            return chunk;
        }
        String tail = chunk.substring(chunk.length() - overlapChars);
        for (int i = 0; i < tail.length() - 1; i++) {
            if (Character.isWhitespace(tail.charAt(i))) {
                tail = tail.substring(i + 1); // start the overlap on a whole word
                break;
            }
        }
        return tail.strip();
    }
}