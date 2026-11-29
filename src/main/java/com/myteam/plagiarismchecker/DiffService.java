package com.myteam.plagiarismchecker;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
/**
 * Builds the side-by-side view for a flagged pair by finding the passages the two
 * texts share.
 *
 * Method: split each text into words, slide a window of K words (a "shingle") over
 * both, and mark every word that sits inside a K-word window also present in the
 * other text. Because it matches shingles rather than aligning line by line, a
 * paragraph that was moved to a different place is still highlighted.
 */
@Service
public class DiffService 
{
    private static final int SHINGLE_SIZE = 4;
    private static final Pattern WORD = Pattern.compile("\\S+");

    public record Segment(String text, boolean matched) { }

    public record DiffResult(List<Segment> left, List<Segment> right, double leftCoverage, double rightCoverage) 
    {
        public double leftCoveragePercent() { return Math.round(leftCoverage * 1000) / 10.0; }
        public double rightCoveragePercent() { return Math.round(rightCoverage * 1000) / 10.0; }
    }

    private record Token(String raw, String normalized, int start, int end) { }

    public DiffResult compare(String textA, String textB) 
    {
        String a = textA == null ? "" : textA;
        String b = textB == null ? "" : textB;

        List<Token> tokensA = tokenize(a);
        List<Token> tokensB = tokenize(b);

        int shingle = Math.max(1, Math.min(SHINGLE_SIZE, Math.min(tokensA.size(), tokensB.size())));

        boolean[] matchedA = markShared(tokensA, tokensB, shingle);
        boolean[] matchedB = markShared(tokensB, tokensA, shingle);

        return new DiffResult(
                toSegments(a, tokensA, matchedA),
                toSegments(b, tokensB, matchedB),
                coverage(matchedA),
                coverage(matchedB));
    }

    private List<Token> tokenize(String text) 
    {
        List<Token> tokens = new ArrayList<>();
        Matcher m = WORD.matcher(text);
        while (m.find()) {
            String raw = m.group();
            String normalized = raw.toLowerCase().replaceAll("[^\\p{L}\\p{N}]", "");
            if (normalized.isEmpty()) 
            {
                normalized = raw.toLowerCase();
            }
            tokens.add(new Token(raw, normalized, m.start(), m.end()));
        }
        return tokens;
    }

    /** For each token of 'source', true if it is part of a shingle that also occurs in 'other'. */
    private boolean[] markShared(List<Token> source, List<Token> other, int shingle) 
    {
        boolean[] marked = new boolean[source.size()];
        if (source.size() < shingle || other.size() < shingle) 
        {
            return marked;
        }

        Set<String> otherShingles = new HashSet<>();
        for (int i = 0; i + shingle <= other.size(); i++) 
        {
            otherShingles.add(shingleKey(other, i, shingle));
        }

        for (int i = 0; i + shingle <= source.size(); i++) 
        {
            if (otherShingles.contains(shingleKey(source, i, shingle))) 
            {
                for (int j = i; j < i + shingle; j++) 
                {
                    marked[j] = true;
                }
            }
        }
        return marked;
    }

    private String shingleKey(List<Token> tokens, int from, int length) 
    {
        StringBuilder key = new StringBuilder();
        for (int i = from; i < from + length; i++) 
        {
            if (i > from) key.append(' ');
            key.append(tokens.get(i).normalized());
        }
        return key.toString();
    }

    /**
     * Rebuilds the original text as runs of matched / unmatched pieces, keeping the
     * original whitespace. Whitespace between two matched words stays inside the
     * highlighted run; any other whitespace is left unhighlighted.
     */
    private List<Segment> toSegments(String text, List<Token> tokens, boolean[] matched) 
    {
        List<Segment> segments = new ArrayList<>();
        if (tokens.isEmpty()) 
        {
            if (!text.isEmpty()) segments.add(new Segment(text, false));
            return segments;
        }

        StringBuilder run = new StringBuilder();
        boolean runFlag = false;
        int previousEnd = 0;

        for (int i = 0; i < tokens.size(); i++) 
        {
            Token token = tokens.get(i);

            String gap = text.substring(previousEnd, token.start());
            boolean gapFlag = i > 0 && matched[i - 1] && matched[i];
            if (!gap.isEmpty()) 
            {
                if (run.length() > 0 && runFlag != gapFlag) 
                {
                    segments.add(new Segment(run.toString(), runFlag));
                    run.setLength(0);
                }
                runFlag = gapFlag;
                run.append(gap);
            }

            if (run.length() > 0 && runFlag != matched[i]) 
            {
                segments.add(new Segment(run.toString(), runFlag));
                run.setLength(0);
            }
            runFlag = matched[i];
            run.append(token.raw());

            previousEnd = token.end();
        }

        String tail = text.substring(previousEnd);
        if (!tail.isEmpty()) 
        {
            if (run.length() > 0 && runFlag) 
            {
                segments.add(new Segment(run.toString(), true));
                run.setLength(0);
                runFlag = false;
            }
            run.append(tail);
        }
        if (run.length() > 0) 
        {
            segments.add(new Segment(run.toString(), runFlag));
        }
        return segments;
    }

    private double coverage(boolean[] matched) 
    {
        if (matched.length == 0) return 0.0;
        int count = 0;
        for (boolean m : matched) if (m) count++;
        return (double) count / matched.length;
    }
}
