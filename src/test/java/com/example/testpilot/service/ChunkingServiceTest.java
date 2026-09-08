package com.example.testpilot.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkingServiceTest {

    private final ChunkingService chunkingService = new ChunkingService();

    @Test
    void smallFileIsOneChunk() {
        String smallSource = "public class Small {}";
        List<String> chunks = chunkingService.chunk(smallSource);
        assertEquals(1, chunks.size());
        assertEquals(smallSource, chunks.get(0));
    }

    @Test
    void largeFileIsSplitIntoMultipleChunks() {
        String oneLine = "// this is a line of padding to make the file large\n";
        StringBuilder largeSource = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            largeSource.append(oneLine);
        }

        List<String> chunks = chunkingService.chunk(largeSource.toString());

        assertTrue(chunks.size() > 1, "Expected more than one chunk for a large file");
        // Rejoining every chunk should reproduce the original content.
        assertEquals(largeSource.toString(), String.join("", chunks));
    }

    @Test
    void getContentForAiAddsATruncationNoteWhenSplit() {
        // Must actually exceed the 4000-character chunk limit - 200 lines
        // of this longer padding text comes to roughly 10,800 characters,
        // comfortably over the limit (the earlier, shorter padding string
        // used here originally only added up to ~3,200 characters, which
        // never triggered chunking at all).
        String oneLine = "// this is a line of padding to make the file large\n";
        StringBuilder largeSource = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            largeSource.append(oneLine);
        }

        String contentForAi = chunkingService.getContentForAi(largeSource.toString());
        assertTrue(contentForAi.contains("too large"));
    }

    @Test
    void getContentForAiReturnsWholeFileWhenSmall() {
        String smallSource = "public class Small {}";
        assertEquals(smallSource, chunkingService.getContentForAi(smallSource));
    }
}
