package com.example.testpilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits a Java file's source code into smaller pieces ("chunks") so
 * we never send an entire huge file to the AI at once.
 *
 * Why this is needed: AI models only accept a limited amount of text
 * in one request (their "context window"). Instead of building a
 * complicated system to search/index the code (a vector database /
 * RAG pipeline), for this version we do the simplest thing that
 * works: if a file is small, treat it as a single chunk; if it is
 * large, cut it into same-sized pieces along line boundaries (so we
 * never split a line of code in half).
 */
@Service
public class ChunkingService {

    // Roughly how many characters of source code we are comfortable
    // sending to the AI in one piece. This is a simple, easy-to-tune
    // number rather than an exact token count.
    private static final int MAX_CHUNK_SIZE_CHARACTERS = 4000;

    /**
     * Splits sourceCode into one or more chunks, each no larger than
     * MAX_CHUNK_SIZE_CHARACTERS (except a single very long line, which
     * is kept whole rather than being cut mid-line).
     */
    public List<String> chunk(String sourceCode) {
        if (sourceCode.length() <= MAX_CHUNK_SIZE_CHARACTERS) {
            return List.of(sourceCode);
        }

        List<String> chunks = new ArrayList<>();
        StringBuilder currentChunk = new StringBuilder();

        // Splitting right after every "\n" (a zero-width lookbehind)
        // keeps each line's own newline attached to it, so appending
        // the pieces back together always reproduces the original
        // text exactly - no special-casing needed for the last line
        // or for a file that doesn't end with a trailing newline.
        for (String line : sourceCode.split("(?<=\n)")) {
            boolean addingLineWouldExceedLimit =
                    currentChunk.length() + line.length() > MAX_CHUNK_SIZE_CHARACTERS
                            && !currentChunk.isEmpty();

            if (addingLineWouldExceedLimit) {
                chunks.add(currentChunk.toString());
                currentChunk = new StringBuilder();
            }

            currentChunk.append(line);
        }

        if (!currentChunk.isEmpty()) {
            chunks.add(currentChunk.toString());
        }

        return chunks;
    }

    /**
     * Convenience method used by the pipeline: returns the text we
     * should actually send to the AI for a given file. If the file
     * fits in one chunk, that's its full source. If it had to be
     * split into multiple chunks, we (for this first version) send
     * only the first chunk, with a note explaining why - a simple,
     * honest limitation rather than a complicated multi-chunk merge.
     */
    public String getContentForAi(String sourceCode) {
        List<String> chunks = chunk(sourceCode);

        if (chunks.size() == 1) {
            return chunks.get(0);
        }

        return chunks.get(0)
                + "\n// NOTE: this class was too large to send in full. "
                + "Showing only the first " + MAX_CHUNK_SIZE_CHARACTERS
                + " characters (chunk 1 of " + chunks.size() + ").";
    }
}
